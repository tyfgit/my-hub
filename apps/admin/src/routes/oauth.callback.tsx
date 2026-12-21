import { createFileRoute } from '@tanstack/react-router'
import { OAuthCallbackPage } from '@/features/auth/components/OAuthCallbackPage'

export const Route = createFileRoute('/oauth/callback')({
  component: OAuthCallbackPage,
})