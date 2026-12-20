import { useQuery } from '@tanstack/react-query'
import { Button } from '@/components/ui/button'

type PingResponse = { status: string; app: string }

async function fetchPing(): Promise<PingResponse> {
  const res = await fetch('/api/ping')
  if (!res.ok) throw new Error(`Request failed: ${res.status}`)
  return res.json() as Promise<PingResponse>
}

function App() {
  const ping = useQuery({ queryKey: ['ping'], queryFn: fetchPing, retry: false })

  return (
    <main className="min-h-screen bg-background text-foreground">
      <div className="mx-auto flex max-w-3xl flex-col gap-6 px-6 py-16">
        <header className="space-y-2">
          <p className="text-sm text-muted-foreground">my-hub · 后台管理</p>
          <h1 className="text-3xl font-semibold tracking-tight">Admin Starter</h1>
          <p className="text-muted-foreground">
            React 19 · Vite · Tailwind v4 · shadcn/ui · TanStack Query
          </p>
        </header>

        <section className="rounded-xl border p-6">
          <div className="flex flex-wrap items-center gap-3">
            <Button onClick={() => ping.refetch()}>检查后端 /api/ping</Button>
            <span className="text-sm text-muted-foreground">
              {ping.isFetching
                ? '请求中…'
                : ping.data
                  ? `${ping.data.app}: ${ping.data.status}`
                  : ping.isError
                    ? '后端未启动或不可达'
                    : '尚未请求'}
            </span>
          </div>
        </section>
      </div>
    </main>
  )
}

export default App