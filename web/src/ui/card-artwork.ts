export interface CardArtworkSources {
  primary: string | null
  fallback: string | null
}

export type CardArtworkAttempt = 'primary' | 'fallback' | 'failed'

export function cardArtworkSources(input: { imageUrl: string | null; fallbackImageUrl?: string | null }): CardArtworkSources {
  const primary = typeof input.imageUrl === 'string' && input.imageUrl.trim() !== '' ? input.imageUrl : null
  const candidate = typeof input.fallbackImageUrl === 'string' && input.fallbackImageUrl.trim() !== '' ? input.fallbackImageUrl : null
  return { primary, fallback: candidate !== null && candidate !== primary ? candidate : null }
}

export function initialArtworkAttempt(sources: CardArtworkSources): CardArtworkAttempt {
  if (sources.primary !== null) return 'primary'
  if (sources.fallback !== null) return 'fallback'
  return 'failed'
}

export function cardArtworkUrl(sources: CardArtworkSources, attempt: CardArtworkAttempt): string | null {
  if (attempt === 'primary') return sources.primary
  if (attempt === 'fallback') return sources.fallback
  return null
}

export function nextArtworkAttempt(sources: CardArtworkSources, attempt: CardArtworkAttempt): CardArtworkAttempt {
  if (attempt === 'primary' && sources.fallback !== null) return 'fallback'
  return 'failed'
}
