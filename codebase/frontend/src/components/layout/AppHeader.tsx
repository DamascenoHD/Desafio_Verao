"use client";

import Image from "next/image";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { BookOpen, Clock3, Home, LogOut, Menu, Users } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  Sheet,
  SheetClose,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
} from "@/components/ui/sheet";
import { useAuth } from "@/contexts/AuthContext";
import { cn } from "@/lib/utils";

const links = [
  { href: "/", label: "Início", icon: Home, masterOnly: false },
  { href: "/admin/usuarios", label: "Usuários", icon: Users, masterOnly: true },
  { href: "/admin/conteudos", label: "Conteúdos", icon: BookOpen, masterOnly: true },
  { href: "/admin/horas", label: "Gerenciar Horas", icon: Clock3, masterOnly: true },
];

export function AppHeader() {
  const pathname = usePathname();
  const { user, logout } = useAuth();
  const visibleLinks = links.filter((link) => !link.masterOnly || user?.perfil === "MASTER");
  const badgeLabel = user?.perfil === "MASTER"
    ? "Master"
    : user?.status === "ELIMINADO" ? "Eliminado" : "Ativo";
  const badgeClassName = user?.status === "ELIMINADO"
    ? "border-red-200 bg-red-50 text-red-700"
    : "border-slate-200 bg-slate-100 text-slate-700";

  return (
    <header className="sticky top-0 z-40 h-14 border-b border-slate-200 bg-white md:h-16">
      <div className="mx-auto flex h-full max-w-5xl items-center gap-3 px-4 sm:px-6">
        <Link href="/" className="flex min-w-0 shrink-0 items-center gap-2.5" aria-label="Desafio Cuiudo — Início">
          <Image
            src="/images/logo-gecomp.jpg"
            alt="Logotipo GECOMP"
            width={36}
            height={36}
            priority
            className="h-8 w-8 rounded-lg object-cover md:h-9 md:w-9"
          />
          <span className="truncate text-base font-bold tracking-tight text-slate-900 md:text-lg">Desafio Cuiudo</span>
        </Link>

        <nav
          aria-label="Navegação principal"
          className="hidden min-w-0 flex-1 items-center gap-1 overflow-x-auto [scrollbar-width:none] [&::-webkit-scrollbar]:hidden md:flex"
        >
          {visibleLinks.map(({ href, label, icon: Icon }) => {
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

        <div className="hidden min-w-0 shrink-0 items-center gap-2 md:flex">
          <span className="max-w-36 truncate text-sm font-medium text-slate-700">{user?.nomeExibicao}</span>
          <Badge className={badgeClassName} variant="secondary">{badgeLabel}</Badge>
          <Button variant="outline" size="sm" className="h-9 shrink-0 px-2.5 sm:px-3" onClick={() => void logout()}>
            <LogOut className="h-4 w-4" />
            Sair
          </Button>
        </div>

        <Sheet>
          <SheetTrigger asChild>
            <Button
              type="button"
              variant="ghost"
              size="icon"
              className="ml-auto h-11 w-11 shrink-0 md:hidden"
              aria-label="Abrir menu de navegação"
            >
              <Menu className="h-5 w-5" aria-hidden="true" />
            </Button>
          </SheetTrigger>
          <SheetContent side="right" className="w-72 bg-white p-4 sm:max-w-72">
            <SheetHeader className="gap-3 border-b border-slate-200 pb-4">
              <div className="flex items-center gap-2.5">
                <Image
                  src="/images/logo-gecomp.jpg"
                  alt=""
                  width={32}
                  height={32}
                  className="h-8 w-8 rounded-md object-cover"
                />
                <SheetTitle>Desafio Cuiudo</SheetTitle>
              </div>
              <SheetDescription className="sr-only">
                Navegação da conta e acesso às páginas do Desafio Cuiudo.
              </SheetDescription>
              <div className="min-w-0">
                <p className="truncate text-sm font-semibold text-slate-900">{user?.nomeExibicao}</p>
                <Badge className={cn("mt-2", badgeClassName)} variant="secondary">{badgeLabel}</Badge>
              </div>
            </SheetHeader>

            <nav aria-label="Navegação mobile" className="flex flex-1 flex-col gap-2 py-2">
              {visibleLinks.map(({ href, label, icon: Icon }) => {
                const active = href === "/" ? pathname === "/" : pathname.startsWith(href);
                return (
                  <div key={href}>
                    <SheetClose asChild>
                      <Link
                        href={href}
                        aria-current={active ? "page" : undefined}
                        className={cn(
                          "flex h-11 w-full items-center gap-3 rounded-md px-3 text-sm font-medium transition-colors",
                          active
                            ? "bg-red-50 font-semibold text-red-700"
                            : "text-slate-700 hover:bg-slate-100 hover:text-slate-900",
                        )}
                      >
                        <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                        {label}
                      </Link>
                    </SheetClose>
                  </div>
                );
              })}
            </nav>

            <div className="mt-auto border-t border-slate-200 pt-4">
              <SheetClose asChild>
                <Button
                  type="button"
                  variant="outline"
                  className="h-11 w-full border-red-200 text-red-700 hover:bg-red-50 hover:text-red-800"
                  onClick={() => void logout()}
                >
                  <LogOut className="h-4 w-4" aria-hidden="true" />
                  Sair
                </Button>
              </SheetClose>
            </div>
          </SheetContent>
        </Sheet>
      </div>
    </header>
  );
}
