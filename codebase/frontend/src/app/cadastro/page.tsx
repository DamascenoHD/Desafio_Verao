"use client";

import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { Eye, EyeOff, Info, LoaderCircle } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { apiClient } from "@/lib/api-client";

const registerSchema = z.object({
  username: z.string().trim().min(3, "O usuário deve possuir ao menos 3 caracteres.").max(40, "O usuário deve possuir no máximo 40 caracteres.").regex(/^[a-zA-Z0-9._]+$/, "Use apenas letras, números, ponto ou underline."),
  nomeExibicao: z.string().trim().min(3, "O nome de exibição deve possuir ao menos 3 caracteres.").max(80, "O nome de exibição deve possuir no máximo 80 caracteres."),
  password: z.string().min(6, "A senha deve possuir ao menos 6 caracteres.").max(100, "A senha deve possuir no máximo 100 caracteres."),
  confirmPassword: z.string().min(1, "Confirme sua senha."),
}).refine((values) => values.password === values.confirmPassword, {
  message: "As senhas não coincidem.",
  path: ["confirmPassword"],
});
type RegisterValues = z.infer<typeof registerSchema>;

export default function CadastroPage() {
  const router = useRouter();
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmation, setShowConfirmation] = useState(false);
  const [requestError, setRequestError] = useState("");
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: { username: "", nomeExibicao: "", password: "", confirmPassword: "" },
  });

  async function onSubmit(values: RegisterValues) {
    setRequestError("");
    try {
      await apiClient.auth.register({ username: values.username, nomeExibicao: values.nomeExibicao, password: values.password });
      toast.success("Cadastro realizado com sucesso! Faça login para começar.");
      router.push("/login");
    } catch (error) {
      const message = error instanceof Error ? error.message : "Não foi possível realizar o cadastro.";
      setRequestError(message);
      toast.error(message);
    }
  }

  return (
    <main className="flex min-h-screen items-center justify-center bg-slate-50 p-4 py-8">
      <Card className="w-full max-w-md rounded-xl border-slate-200 p-6 shadow-sm sm:p-8">
        <div className="mb-6 text-center">
          <Image src="/images/logo-gecomp.jpg" alt="Logotipo GECOMP" width={56} height={56} priority sizes="56px" className="mx-auto mb-3 h-14 w-14 rounded-lg object-cover" />
          <h1 className="text-2xl font-bold text-slate-900">Desafio Cuiudo</h1>
          <p className="mt-1 text-sm text-slate-600">Criar nova conta</p>
        </div>

        <form className="space-y-4" onSubmit={handleSubmit(onSubmit)} noValidate>
          <div className="space-y-1.5">
            <Label htmlFor="username">Usuário</Label>
            <Input id="username" autoComplete="username" placeholder="ex.: joao.silva" aria-invalid={Boolean(errors.username)} {...register("username")} />
            <p className="text-xs text-slate-500">Apenas letras, números, ponto ou underline (3 a 40 caracteres).</p>
            {errors.username && <p className="text-xs text-red-700">{errors.username.message}</p>}
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="nomeExibicao">Nome de exibição</Label>
            <Input id="nomeExibicao" placeholder="Como você aparecerá para os outros alunos" aria-invalid={Boolean(errors.nomeExibicao)} {...register("nomeExibicao")} />
            {errors.nomeExibicao && <p className="text-xs text-red-700">{errors.nomeExibicao.message}</p>}
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="password">Senha</Label>
            <div className="relative">
              <Input id="password" type={showPassword ? "text" : "password"} autoComplete="new-password" placeholder="Mínimo 6 caracteres" className="pr-11" aria-invalid={Boolean(errors.password)} {...register("password")} />
              <button type="button" onClick={() => setShowPassword((value) => !value)} aria-label={showPassword ? "Ocultar senha" : "Mostrar senha"} className="absolute inset-y-0 right-0 flex w-10 items-center justify-center text-slate-500 hover:text-slate-900">{showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}</button>
            </div>
            {errors.password && <p className="text-xs text-red-700">{errors.password.message}</p>}
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="confirmPassword">Confirmar senha</Label>
            <div className="relative">
              <Input id="confirmPassword" type={showConfirmation ? "text" : "password"} autoComplete="new-password" placeholder="Repita sua senha" className="pr-11" aria-invalid={Boolean(errors.confirmPassword)} {...register("confirmPassword")} />
              <button type="button" onClick={() => setShowConfirmation((value) => !value)} aria-label={showConfirmation ? "Ocultar confirmação de senha" : "Mostrar confirmação de senha"} className="absolute inset-y-0 right-0 flex w-10 items-center justify-center text-slate-500 hover:text-slate-900">{showConfirmation ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}</button>
            </div>
            {errors.confirmPassword && <p className="text-xs text-red-700">{errors.confirmPassword.message}</p>}
          </div>

          <div className="flex gap-2 rounded-md border border-slate-200 bg-slate-50 p-3 text-xs leading-relaxed text-slate-600">
            <Info className="mt-0.5 h-4 w-4 shrink-0 text-slate-500" />
            <p>Você iniciará com 1 bloqueio de ofensiva. Seu primeiro desconto diário ocorrerá apenas no próximo dia útil.</p>
          </div>
          {requestError && <div role="alert" className="rounded-md border border-red-200 bg-red-50 p-3 text-sm text-red-700">{requestError}</div>}
          <Button type="submit" size="lg" className="h-11 w-full bg-red-700 font-semibold text-white hover:bg-red-800" disabled={isSubmitting}>
            {isSubmitting && <LoaderCircle className="h-4 w-4 animate-spin" />}
            {isSubmitting ? "Cadastrando..." : "Cadastrar"}
          </Button>
        </form>
        <p className="mt-5 text-center text-sm text-slate-600">Já possui conta? <Link href="/login" className="font-semibold text-red-700 hover:text-red-800">Voltar ao login</Link></p>
      </Card>
    </main>
  );
}
