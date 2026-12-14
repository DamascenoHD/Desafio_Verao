-- Schema inicial do Desafio Cuiudo. Fonte: business-rules-details.md, seção 6.2.

CREATE TABLE IF NOT EXISTS users (
    id                    INTEGER PRIMARY KEY AUTOINCREMENT,
    username              TEXT NOT NULL COLLATE NOCASE,
    display_name          TEXT NOT NULL,
    password_hash         TEXT NOT NULL,
    role                  TEXT NOT NULL CHECK (role IN ('MASTER', 'STUDENT')),
    status                TEXT NOT NULL CHECK (status IN ('ATIVO', 'ELIMINADO', 'REMOVIDO')),
    is_challenge_exempt   INTEGER NOT NULL DEFAULT 0 CHECK (is_challenge_exempt IN (0, 1)),
    balance_minutes       INTEGER NOT NULL DEFAULT 0,
    block_cards           INTEGER NOT NULL DEFAULT 1 CHECK (block_cards >= 0),
    first_deduction_date  TEXT NOT NULL,     -- YYYY-MM-DD (America/Sao_Paulo)
    next_block_grant_date TEXT NOT NULL,     -- YYYY-MM-DD (America/Sao_Paulo)
    eliminated_at         TEXT NULL,         -- YYYY-MM-DD (America/Sao_Paulo)
    created_at            TEXT NOT NULL,     -- ISO-8601 UTC
    updated_at            TEXT NOT NULL,     -- ISO-8601 UTC
    deleted_at            TEXT NULL          -- ISO-8601 UTC
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_users_username_active
    ON users(username) WHERE deleted_at IS NULL;

CREATE INDEX IF NOT EXISTS ix_users_status_exempt
    ON users(status, is_challenge_exempt) WHERE deleted_at IS NULL;


CREATE TABLE IF NOT EXISTS contents (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    name               TEXT NOT NULL COLLATE NOCASE,
    is_active          INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1)),
    created_by_user_id INTEGER NOT NULL REFERENCES users(id),
    created_at         TEXT NOT NULL,
    deleted_at         TEXT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_contents_name_active
    ON contents(name) WHERE is_active = 1;


CREATE TABLE IF NOT EXISTS study_sessions (
    id                     INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id                INTEGER NOT NULL REFERENCES users(id),
    content_id             INTEGER NOT NULL REFERENCES contents(id),
    started_at             TEXT NOT NULL, -- ISO-8601 UTC
    last_checkpoint_at     TEXT NOT NULL, -- ISO-8601 UTC
    ended_at               TEXT NULL,     -- ISO-8601 UTC
    status                 TEXT NOT NULL CHECK (
                               status IN (
                                   'EM_ANDAMENTO',
                                   'FINALIZADA_MANUAL',
                                   'FINALIZADA_TIMEOUT_2H',
                                   'FINALIZADA_ADMIN',
                                   'AJUSTADA_ADMIN'
                               )
                           ),
    total_credited_minutes INTEGER NOT NULL DEFAULT 0 CHECK (total_credited_minutes >= 0 AND total_credited_minutes <= 120),
    removed_minutes        INTEGER NOT NULL DEFAULT 0 CHECK (removed_minutes >= 0 AND removed_minutes <= total_credited_minutes),
    timeout_notified       INTEGER NOT NULL DEFAULT 0 CHECK (timeout_notified IN (0, 1)),
    created_at             TEXT NOT NULL,
    updated_at             TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_active_study_session_user
    ON study_sessions(user_id) WHERE status = 'EM_ANDAMENTO';

CREATE INDEX IF NOT EXISTS ix_study_sessions_status_started
    ON study_sessions(status, started_at);


CREATE TABLE IF NOT EXISTS study_session_daily_slices (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    session_id       INTEGER NOT NULL REFERENCES study_sessions(id),
    user_id          INTEGER NOT NULL REFERENCES users(id),
    content_id       INTEGER NOT NULL REFERENCES contents(id),
    reference_date   TEXT NOT NULL, -- YYYY-MM-DD (America/Sao_Paulo)
    credited_minutes INTEGER NOT NULL CHECK (credited_minutes >= 0),
    removed_minutes  INTEGER NOT NULL DEFAULT 0 CHECK (removed_minutes >= 0 AND removed_minutes <= credited_minutes),
    created_at       TEXT NOT NULL,
    updated_at       TEXT NOT NULL,
    UNIQUE(session_id, reference_date)
);

CREATE INDEX IF NOT EXISTS ix_slices_user_date
    ON study_session_daily_slices(user_id, reference_date);

CREATE INDEX IF NOT EXISTS ix_slices_user_content
    ON study_session_daily_slices(user_id, content_id);


CREATE TABLE IF NOT EXISTS admin_adjustments (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    admin_user_id  INTEGER NOT NULL REFERENCES users(id),
    target_user_id INTEGER NOT NULL REFERENCES users(id),
    action_type    TEXT NOT NULL CHECK (
                       action_type IN (
                           'CREATE_USER',
                           'DELETE_USER',
                           'REACTIVATE_USER',
                           'GRANT_BLOCK_CARDS',
                           'CREATE_CONTENT',
                           'DELETE_CONTENT',
                           'REMOVE_HOURS',
                           'FORCE_STOP_SESSION'
                       )
                   ),
    session_id     INTEGER NULL REFERENCES study_sessions(id),
    content_id     INTEGER NULL REFERENCES contents(id),
    minutes_delta  INTEGER NULL,
    cards_delta    INTEGER NULL,
    reason         TEXT NOT NULL,
    created_at     TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_admin_adjustments_target_created
    ON admin_adjustments(target_user_id, created_at DESC);


CREATE TABLE IF NOT EXISTS hour_ledger (
    id                    INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id               INTEGER NOT NULL REFERENCES users(id),
    reference_date        TEXT NOT NULL, -- YYYY-MM-DD (America/Sao_Paulo)
    entry_type            TEXT NOT NULL CHECK (
                              entry_type IN (
                                  'STUDY_CREDIT',
                                  'DAILY_DEDUCTION',
                                  'BLOCK_CARD_COMPENSATION',
                                  'ADMIN_HOUR_REMOVAL',
                                  'ADMIN_REACTIVATION_RESET'
                              )
                          ),
    delta_minutes         INTEGER NOT NULL,
    balance_after_minutes INTEGER NOT NULL,
    session_id            INTEGER NULL REFERENCES study_sessions(id),
    admin_adjustment_id   INTEGER NULL REFERENCES admin_adjustments(id),
    description           TEXT NOT NULL,
    created_at            TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_hour_ledger_user_created
    ON hour_ledger(user_id, created_at DESC);


CREATE TABLE IF NOT EXISTS block_card_ledger (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id             INTEGER NOT NULL REFERENCES users(id),
    reference_date      TEXT NOT NULL, -- YYYY-MM-DD (America/Sao_Paulo)
    event_type          TEXT NOT NULL CHECK (
                            event_type IN (
                                'INITIAL_GRANT',
                                'CYCLE_30_DAYS_GRANT',
                                'AUTO_CONSUME',
                                'ADMIN_GRANT'
                            )
                        ),
    delta_cards         INTEGER NOT NULL,
    balance_after_cards INTEGER NOT NULL CHECK (balance_after_cards >= 0),
    admin_adjustment_id INTEGER NULL REFERENCES admin_adjustments(id),
    description         TEXT NOT NULL,
    created_at          TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS ix_block_card_ledger_user_created
    ON block_card_ledger(user_id, created_at DESC);


CREATE TABLE IF NOT EXISTS daily_calendar_status (
    id                      INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id                 INTEGER NOT NULL REFERENCES users(id),
    reference_date          TEXT NOT NULL, -- YYYY-MM-DD (America/Sao_Paulo)
    studied_net_minutes     INTEGER NOT NULL DEFAULT 0,
    deducted_minutes        INTEGER NOT NULL DEFAULT 0,
    block_consumed          INTEGER NOT NULL DEFAULT 0 CHECK (block_consumed IN (0, 1)),
    calendar_status         TEXT NOT NULL CHECK (
                                calendar_status IN ('VERDE', 'AMARELO', 'VERMELHO', 'CAVEIRA', 'NEUTRO')
                            ),
    closing_balance_minutes INTEGER NOT NULL,
    closed_at               TEXT NOT NULL,
    UNIQUE(user_id, reference_date)
);

CREATE INDEX IF NOT EXISTS ix_daily_calendar_user_date
    ON daily_calendar_status(user_id, reference_date);


CREATE TABLE IF NOT EXISTS daily_job_runs (
    reference_date  TEXT PRIMARY KEY, -- YYYY-MM-DD (America/Sao_Paulo)
    executed_at     TEXT NOT NULL,
    processed_users INTEGER NOT NULL DEFAULT 0,
    status          TEXT NOT NULL CHECK (status IN ('CONCLUIDO', 'FALHOU'))
);
