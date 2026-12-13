const SAO_PAULO_TIME_ZONE = "America/Sao_Paulo";

export function formatMinutesToHoursMinutes(minutes: number): string {
  const absoluteMinutes = Math.abs(Math.trunc(minutes));
  const hours = Math.floor(absoluteMinutes / 60);
  const remainingMinutes = absoluteMinutes % 60;
  const sign = minutes < 0 ? "-" : "";
  return `${sign}${hours}h ${String(remainingMinutes).padStart(2, "0")}min`;
}

export function formatMinutesToHHMM(minutes: number): string {
  const absoluteMinutes = Math.abs(Math.trunc(minutes));
  const hours = Math.floor(absoluteMinutes / 60);
  const remainingMinutes = absoluteMinutes % 60;
  const sign = minutes < 0 ? "-" : "";
  return `${sign}${String(hours).padStart(2, "0")}:${String(remainingMinutes).padStart(2, "0")}`;
}

export function formatMonthYearPTBR(ano: number, mes: number): string {
  const value = new Intl.DateTimeFormat("pt-BR", {
    month: "long",
    timeZone: "UTC",
  }).format(new Date(Date.UTC(ano, mes - 1, 1)));
  const capitalizedMonth = value.charAt(0).toLocaleUpperCase("pt-BR") + value.slice(1);
  return `${capitalizedMonth} ${ano}`;
}

export function formatDatePTBR(dateStr: string): string {
  if (!dateStr) return "—";
  const dateOnly = /^(\d{4})-(\d{2})-(\d{2})$/.exec(dateStr);
  if (dateOnly) return `${dateOnly[3]}/${dateOnly[2]}/${dateOnly[1]}`;

  const date = new Date(dateStr);
  if (Number.isNaN(date.getTime())) return "—";
  return new Intl.DateTimeFormat("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    timeZone: SAO_PAULO_TIME_ZONE,
  }).format(date);
}

export function formatDateTimePTBR(isoStr: string): string {
  if (!isoStr) return "—";
  const date = new Date(isoStr);
  if (Number.isNaN(date.getTime())) return "—";
  const parts = new Intl.DateTimeFormat("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
    timeZone: SAO_PAULO_TIME_ZONE,
  }).formatToParts(date);
  const part = (type: string) =>
    parts.find((item) => item.type === type)?.value ?? "";
  return `${part("day")}/${part("month")} ${part("hour")}:${part("minute")}`;
}
