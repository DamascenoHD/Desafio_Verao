import { NextRequest, NextResponse } from "next/server";

export const dynamic = "force-dynamic";

const FORWARDED_HEADERS = [
  "cookie",
  "content-type",
  "x-requested-with",
  "x-correlation-id",
  "authorization",
  "origin",
] as const;

type RouteContext = {
  params: Promise<{ path: string[] }>;
};

async function proxyRequest(request: NextRequest, context: RouteContext): Promise<NextResponse> {
  const { path } = await context.params;
  if (!Array.isArray(path) || path.length === 0 || path.some((segment) => !/^[A-Za-z0-9_-]+$/.test(segment))) {
    return NextResponse.json(
      {
        timestamp: new Date().toISOString(),
        status: 400,
        erro: "CAMINHO_INVALIDO",
        mensagem: "O caminho solicitado é inválido.",
        caminho: request.nextUrl.pathname,
        correlationId: request.headers.get("x-correlation-id") ?? "bff",
        detalhes: [],
      },
      { status: 400 },
    );
  }

  const backendBaseUrl = (process.env.BACKEND_INTERNAL_URL || "http://localhost:8080").replace(/\/+$/, "");
  const targetUrl = `${backendBaseUrl}/api/v1/${path.join("/")}${request.nextUrl.search}`;
  const headers = new Headers();

  for (const headerName of FORWARDED_HEADERS) {
    const value = request.headers.get(headerName);
    if (value !== null) headers.set(headerName, value);
  }

  const hasBody = !["GET", "HEAD"].includes(request.method.toUpperCase());
  const body = hasBody ? await request.arrayBuffer() : undefined;

  try {
    const backendResponse = await fetch(targetUrl, {
      method: request.method,
      headers,
      body,
      cache: "no-store",
    });

    const responseHeaders = new Headers();
    const contentType = backendResponse.headers.get("content-type");
    const correlationId = backendResponse.headers.get("x-correlation-id");
    if (contentType) responseHeaders.set("content-type", contentType);
    if (correlationId) responseHeaders.set("x-correlation-id", correlationId);
    responseHeaders.set("cache-control", "no-store");

    for (const cookie of backendResponse.headers.getSetCookie()) {
      responseHeaders.append("set-cookie", cookie);
    }

    return new NextResponse(backendResponse.body, {
      status: backendResponse.status,
      headers: responseHeaders,
    });
  } catch {
    const correlationId = request.headers.get("x-correlation-id") ?? "bff-backend-indisponivel";
    return NextResponse.json(
      {
        timestamp: new Date().toISOString(),
        status: 502,
        erro: "SERVICO_INDISPONIVEL",
        mensagem: "Serviço temporariamente indisponível. Tente novamente em instantes.",
        caminho: request.nextUrl.pathname,
        correlationId,
        detalhes: [],
      },
      { status: 502, headers: { "x-correlation-id": correlationId, "cache-control": "no-store" } },
    );
  }
}

export const GET = proxyRequest;
export const POST = proxyRequest;
export const PUT = proxyRequest;
export const PATCH = proxyRequest;
export const DELETE = proxyRequest;
