"use client";

import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { Eye, EyeOff, LoaderCircle } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { useAuth } from "@/contexts/AuthContext";
import { useEffect } from "react";

const loginSchema = z.object({
  username: z.string().trim().min(1, "Informe seu nome de usuário."),
  password: z.string().min(1, "Informe sua senha."),
});
type LoginValues = z.infer<typeof loginSchema>;

export default function LoginPage() {
  const router = useRouter();
  const { login, user, isLoading } = useAuth();
  const [showPassword, setShowPassword] = useState(false);
  const [requestError, setRequestError] = useState("");
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { username: "", password: "" },
  });

  useEffect(() => {
    if (!isLoading && user) router.replace("/");
  }, [isLoading, user, router]);

  async function onSubmit(values: LoginValues) {
    setRequestError("");
    try {
      await login(values);
      toast.success("Login realizado com sucesso!");
      router.replace("/");
    } catch (error) {
      const message = error instanceof Error ? error.message : "Não foi possível realizar o login.";
      setRequestError(message);
      toast.error(message);
    }
  }

  return (
    <main className="flex min-h-screen items-center justify-center bg-slate-50 p-4">
      <Card className="w-full max-w-md rounded-xl border-slate-200 p-6 shadow-sm sm:p-8">
        <div className="mb-7 text-center">
          <Image src="/images/logo-gecomp.jpg" alt="Logotipo do Grêmio da Engenharia de Computação" width={64} height={64} priority sizes="64px" className="mx-auto mb-3 h-16 w-16 rounded-lg object-cover" />
          <h1 className="text-2xl font-bold text-slate-900">Desafio Cuiudo</h1>
          <p className="mt-1 text-sm text-slate-600">Entrar na sua conta</p>
        </div>

        <form className="space-y-5" onSubmit={handleSubmit(onSubmit)} noValidate>
          <div className="space-y-2">
            <Label htmlFor="username">Usuário</Label>
            <Input id="username" autoComplete="username" placeholder="Digite seu usuário" aria-invalid={Boolean(errors.username)} {...register("username")} />
            {errors.username && <p className="text-xs text-red-700">{errors.username.message}</p>}
          </div>
          <div className="space-y-2">
            <Label htmlFor="password">Senha</Label>
            <div className="relative">
              <Input id="password" type={showPassword ? "text" : "password"} autoComplete="current-password" placeholder="••••••••" className="pr-11" aria-invalid={Boolean(errors.password)} {...register("password")} />
              <button type="button" onClick={() => setShowPassword((value) => !value)} aria-label={showPassword ? "Ocultar senha" : "Mostrar senha"} className="absolute inset-y-0 right-0 flex w-10 items-center justify-center text-slate-500 hover:text-slate-900">
                {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
            {errors.password && <p className="text-xs text-red-700">{errors.password.message}</p>}
          </div>
          {requestError && <div role="alert" className="rounded-md border border-red-200 bg-red-50 p-3 text-sm text-red-700">{requestError}</div>}
          <Button type="submit" size="lg" className="h-11 w-full bg-red-700 font-semibold text-white hover:bg-red-800" disabled={isSubmitting}>
            {isSubmitting && <LoaderCircle className="h-4 w-4 animate-spin" />}
            {isSubmitting ? "Entrando..." : "Entrar"}
          </Button>
        </form>

        <div className="my-5 border-t border-slate-200" />
        <p className="text-center text-sm text-slate-600">Não tem conta? <Link href="/cadastro" className="font-semibold text-red-700 hover:text-red-800">Cadastre-se</Link></p>
      </Card>
    </main>
  );
}
