"use client";

import { useEffect, useRef } from "react";
import type { ReactNode } from "react";
import { useRouter } from "next/navigation";
import { LoaderCircle } from "lucide-react";
import { toast } from "sonner";
import { useAuth } from "@/contexts/AuthContext";

export default function AdminLayout({ children }: { children: ReactNode }) {
  const { user, isLoading } = useAuth();
  const router = useRouter();
  const notified = useRef(false);

  useEffect(() => {
    if (isLoading) return;
    if (!user) {
      router.replace("/login");
      return;
    }
    if (user.perfil !== "MASTER") {
      if (!notified.current) {
        toast.error("Acesso restrito ao administrador.");
        notified.current = true;
      }
      router.replace("/");
    }
  }, [isLoading, user, router]);

  if (isLoading || !user || user.perfil !== "MASTER") {
    return (
      <div className="flex min-h-[40vh] items-center justify-center text-sm text-slate-600">
        <div className="flex items-center gap-2"><LoaderCircle className="h-5 w-5 animate-spin text-red-700" />Verificando permissões...</div>
      </div>
    );
  }

  return <>{children}</>;
}
