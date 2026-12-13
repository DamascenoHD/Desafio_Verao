import Image from "next/image";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";

export default function SetupPage() {
  return (
    <main className="flex min-h-screen items-center justify-center px-4 py-10">
      <Card className="w-full max-w-xl border-slate-200 shadow-sm">
        <CardHeader className="items-center gap-5 text-center">
          <Image
            src="/images/logo-gecomp.jpg"
            alt="Logotipo do Grêmio da Engenharia de Computação"
            width={160}
            height={160}
            priority
            sizes="160px"
            className="h-32 w-32 rounded-lg object-cover sm:h-40 sm:w-40"
          />
          <div className="space-y-2">
            <CardTitle className="text-2xl font-bold tracking-tight sm:text-3xl">
              Desafio Cuiudo — Ambiente Inicializado
            </CardTitle>
            <CardDescription className="text-base">
              Estrutura inicial do projeto pronta para as próximas etapas de desenvolvimento.
            </CardDescription>
          </div>
        </CardHeader>
        <CardContent className="flex justify-center pb-7">
          <Badge className="border-green-200 bg-green-50 px-3 py-1 text-sm text-green-800 hover:bg-green-50">
            Ambiente configurado
          </Badge>
        </CardContent>
      </Card>
    </main>
  );
}
