import { Spinner } from '@/components/ui/spinner'

export function FullScreenLoading({ label }: { label: string }) {
  return (
    <div className="flex min-h-screen items-center justify-center bg-muted">
      <div className="flex items-center gap-2 text-sm text-muted-foreground">
        <Spinner data-icon="inline-start" />
        {label}
      </div>
    </div>
  )
}