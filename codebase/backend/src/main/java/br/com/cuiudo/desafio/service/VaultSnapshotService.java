package br.com.cuiudo.desafio.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.sqlite.SQLiteConfig;

import br.com.cuiudo.desafio.dto.internal.VaultSnapshotJobResponse;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;

/** Cria uma cópia consistente do SQLite, valida-a e a envia de forma somente-criação ao GCS. */
@Service
public class VaultSnapshotService {

    private static final Logger LOGGER = LoggerFactory.getLogger(VaultSnapshotService.class);
    private static final DateTimeFormatter FILE_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final int HASH_BUFFER_SIZE = 8192;

    private final JdbcTemplate jdbcTemplate;
    private final boolean vaultEnabled;
    private final String bucketName;
    private final Path tempDirectory;
    private final String gcpProjectId;
    private final ReentrantLock snapshotLock = new ReentrantLock();

    public VaultSnapshotService(
            JdbcTemplate jdbcTemplate,
            @Value("${VAULT_ENABLED:false}") boolean vaultEnabled,
            @Value("${VAULT_GCS_BUCKET:}") String bucketName,
            @Value("${APP_TEMP_DIR:/app/tmp}") String tempDirectory,
            @Value("${GCP_PROJECT_ID:pptnc-stage}") String gcpProjectId) {
        this.jdbcTemplate = jdbcTemplate;
        this.vaultEnabled = vaultEnabled;
        this.bucketName = bucketName == null ? "" : bucketName.trim();
        this.tempDirectory = Path.of(tempDirectory).toAbsolutePath().normalize();
        this.gcpProjectId = gcpProjectId;
    }

    public VaultSnapshotJobResponse createSnapshot() {
        snapshotLock.lock();
        Path snapshotFile = null;
        try {
            if (vaultEnabled && bucketName.isBlank()) {
                throw new IllegalStateException("VAULT_GCS_BUCKET deve ser configurada quando VAULT_ENABLED=true.");
            }

            Files.createDirectories(tempDirectory);
            Instant snapshotInstant = Instant.now();
            String timestamp = FILE_TIMESTAMP.format(snapshotInstant);
            String fileName = "cuiudo-vault-" + timestamp + ".db";
            snapshotFile = tempDirectory.resolve(fileName);
            Files.deleteIfExists(snapshotFile);

            String escapedPath = snapshotFile.toString().replace("'", "''");
            jdbcTemplate.execute("VACUUM INTO '" + escapedPath + "'");

            validateIntegrity(snapshotFile);
            String sha256 = calculateSha256(snapshotFile);
            String year = timestamp.substring(0, 4);
            String month = timestamp.substring(4, 6);
            String objectPath = "snapshots/" + year + "/" + month + "/" + fileName;

            if (vaultEnabled) {
                uploadSnapshot(snapshotFile, fileName, objectPath, sha256);
            } else {
                LOGGER.info("Snapshot local validado. arquivo={} integridade=ok sha256={}", fileName, sha256);
            }

            return new VaultSnapshotJobResponse(objectPath, sha256, "ok");
        } catch (IOException | SQLException | NoSuchAlgorithmException exception) {
            LOGGER.error("Falha ao gerar ou validar o snapshot do Vault.", exception);
            throw new IllegalStateException("Não foi possível gerar e validar o snapshot do banco de dados.", exception);
        } finally {
            try {
                if (snapshotFile != null) {
                    Files.deleteIfExists(snapshotFile);
                }
            } catch (IOException cleanupException) {
                LOGGER.error("Não foi possível remover o arquivo temporário do snapshot: {}", snapshotFile,
                        cleanupException);
                throw new IllegalStateException(
                        "Não foi possível remover o arquivo temporário do snapshot.", cleanupException);
            } finally {
                snapshotLock.unlock();
            }
        }
    }

    private void validateIntegrity(Path snapshotFile) throws SQLException {
        SQLiteConfig sqliteConfig = new SQLiteConfig();
        sqliteConfig.setReadOnly(true);
        String jdbcUrl = "jdbc:sqlite:" + snapshotFile.toAbsolutePath();
        try (Connection connection = DriverManager.getConnection(jdbcUrl, sqliteConfig.toProperties());
                Statement statement = connection.createStatement();
                var resultSet = statement.executeQuery("PRAGMA integrity_check")) {
            List<String> integrityResults = new java.util.ArrayList<>();
            while (resultSet.next()) {
                integrityResults.add(resultSet.getString(1));
            }
            if (!integrityResults.equals(List.of("ok"))) {
                LOGGER.error("PRAGMA integrity_check falhou para {}: {}", snapshotFile, integrityResults);
                throw new SQLException("PRAGMA integrity_check não retornou somente 'ok'.");
            }
        }
    }

    private String calculateSha256(Path file) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[HASH_BUFFER_SIZE];
            int bytesRead;
            while ((bytesRead = input.read(buffer)) != -1) {
                digest.update(buffer, 0, bytesRead);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private void uploadSnapshot(Path snapshotFile, String fileName, String objectPath, String sha256)
            throws IOException {
        Storage storage = StorageOptions.newBuilder().setProjectId(gcpProjectId).build().getService();

        BlobInfo databaseInfo = BlobInfo.newBuilder(BlobId.of(bucketName, objectPath))
                .setContentType("application/vnd.sqlite3")
                .setMetadata(Map.of("sha256", sha256))
                .build();
        storage.createFrom(databaseInfo, snapshotFile, Storage.BlobWriteOption.doesNotExist());

        String manifestPath = objectPath + ".sha256";
        String manifest = sha256 + "  " + fileName + "\n";
        BlobInfo manifestInfo = BlobInfo.newBuilder(BlobId.of(bucketName, manifestPath))
                .setContentType("text/plain")
                .setMetadata(Map.of("sha256", sha256))
                .build();
        byte[] manifestBytes = manifest.getBytes(StandardCharsets.UTF_8);
        try (InputStream manifestInput = new ByteArrayInputStream(manifestBytes)) {
            storage.create(manifestInfo, manifestInput, Storage.BlobWriteOption.doesNotExist());
        }
        LOGGER.info("Snapshot imutável enviado ao GCS. bucket={} arquivo={} sha256={}",
                bucketName, objectPath, sha256);
    }
}
