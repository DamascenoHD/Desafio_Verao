"use client";

import Image from "next/image";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { BookOpen, Clock3, Home, LogOut, Users } from "lucide-react";
import { toast } from "sonner";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { apiClient } from "@/lib/api-client";
import { cn } from "@/lib/utils";

const links = [
  { href: "/", label: "Início", icon: Home },
  { href: "/admin/usuarios", label: "Usuários", icon: Users },
  { href: "/admin/conteudos", label: "Conteúdos", icon: BookOpen },
  { href: "/admin/horas", label: "Gerenciar Horas", icon: Clock3 },
];

export function AppHeader() {
  const pathname = usePathname();
  const router = useRouter();

  async function handleLogout() {
    try {
      await apiClient.auth.logout();
      toast.success("Sessão encerrada (modo protótipo).");
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Não foi possível encerrar a sessão.");
    } finally {
      router.push("/login");
    }
  }

  return (
    <header className="sticky top-0 z-40 h-16 border-b border-slate-200 bg-white">
      <div className="mx-auto flex h-full max-w-5xl items-center gap-3 px-4 sm:px-6">
        <Link href="/" className="flex shrink-0 items-center gap-2.5" aria-label="Desafio Cuiudo — Início">
          <Image src="/images/logo-gecomp.jpg" alt="Logotipo GECOMP" width={36} height={36} priority className="h-9 w-9 rounded-lg object-cover" />
          <span className="hidden whitespace-nowrap text-lg font-bold tracking-tight text-slate-900 sm:inline">Desafio Cuiudo</span>
        </Link>

        <nav aria-label="Navegação principal" className="flex min-w-0 flex-1 items-center gap-1 overflow-x-auto [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
          {links.map(({ href, label, icon: Icon }) => {
            const active = href === "/" ? pathname === "/" : pathname.startsWith(href);
            return (
              <Link
                key={href}
                href={href}
                className={cn(
                  "inline-flex h-10 shrink-0 items-center gap-1.5 rounded-md px-2.5 text-sm font-medium transition-colors sm:px-3",
                  active ? "bg-red-50 font-semibold text-red-700" : "text-slate-600 hover:bg-slate-100 hover:text-slate-900",
                )}
                aria-current={active ? "page" : undefined}
              >
                <Icon className="h-4 w-4" />
                {label}
              </Link>
            );
          })}
        </nav>

        <div className="hidden shrink-0 items-center gap-2 sm:flex">
          <span className="max-w-36 truncate text-sm font-medium text-slate-700">Guilherme Ottz</span>
          <Badge variant="secondary" className="border-slate-200 bg-slate-100 text-slate-700">Ativo</Badge>
        </div>
        <Button variant="outline" size="sm" className="h-9 shrink-0 px-2.5 sm:px-3" onClick={handleLogout}>
          <LogOut className="h-4 w-4" />
          <span className="hidden sm:inline">Sair</span>
        </Button>
      </div>
    </header>
  );
}
