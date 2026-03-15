/**
 * Feature flag service — fetches flags from the backend and caches them for 60 seconds.
 */

import http from '../api/httpClient'

// ── Flag name constants (mirror backend FeatureFlags.java) ────────────────────
export const VIDEO_POSTS             = 'video-posts'
export const AI_JOB_RECOMMENDATIONS = 'ai-job-recommendations'
export const PREMIUM_ACCOUNTS        = 'premium-accounts'

// ── Internal cache ────────────────────────────────────────────────────────────
const CACHE_TTL_MS = 60_000

let cachedFlags: Record<string, boolean> = {}
let cacheExpiry = 0
let fetchPromise: Promise<void> | null = null

async function loadFlags(): Promise<void> {
  try {
    const { data } = await http.get<Record<string, boolean>>('/feature-flags')
    cachedFlags = data ?? {}
    cacheExpiry = Date.now() + CACHE_TTL_MS
  } catch {
    // Keep previous cached values; extend TTL to avoid hammering the backend
    cacheExpiry = Date.now() + CACHE_TTL_MS
  } finally {
    fetchPromise = null
  }
}

function ensureFresh(): void {
  if (Date.now() < cacheExpiry) return
  if (fetchPromise) return
  fetchPromise = loadFlags()
}

// ── Public API ────────────────────────────────────────────────────────────────

/**
 * Returns whether the given feature flag is enabled.
 * Uses cached value; triggers a background refresh when the cache is stale.
 */
export function isEnabled(flagName: string): boolean {
  ensureFresh()
  return cachedFlags[flagName] ?? false
}
