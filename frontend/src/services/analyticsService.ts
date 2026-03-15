/**
 * Analytics service — sends events to AWS Kinesis Data Streams.
 * Fire-and-forget: never throws, never blocks the UI.
 * Batches up to 10 events or flushes every 5 seconds.
 */

// ── Event types ───────────────────────────────────────────────────────────────
export const AnalyticsEvents = {
  POST_VIEWED:       'POST_VIEWED',
  JOB_CLICKED:       'JOB_CLICKED',
  PROFILE_VISITED:   'PROFILE_VISITED',
  SEARCH_PERFORMED:  'SEARCH_PERFORMED',
} as const

export type AnalyticsEventType = typeof AnalyticsEvents[keyof typeof AnalyticsEvents]

// ── Config from Vite env vars ─────────────────────────────────────────────────
// eslint-disable-next-line @typescript-eslint/no-explicit-any
const _env = (import.meta as any).env ?? {}
const STREAM_NAME = (_env.VITE_KINESIS_STREAM_NAME as string | undefined) ?? 'linkedin-clone-analytics'
const AWS_REGION  = (_env.VITE_AWS_REGION as string | undefined) ?? 'us-east-1'

// ── Session ID (stable for the browser tab lifetime) ─────────────────────────
const SESSION_ID = crypto.randomUUID()

// ── Batch buffer ──────────────────────────────────────────────────────────────
interface AnalyticsEvent {
  eventType: string
  userId: string | null
  timestamp: string
  sessionId: string
  data: Record<string, unknown>
}

const MAX_BATCH_SIZE = 10
const FLUSH_INTERVAL_MS = 5_000

let buffer: AnalyticsEvent[] = []
let flushTimer: ReturnType<typeof setTimeout> | null = null

function getUserId(): string | null {
  try {
    const stored = localStorage.getItem('auth')
    if (!stored) return null
    const parsed = JSON.parse(stored)
    return parsed?.userId ?? null
  } catch {
    return null
  }
}

async function flush(): Promise<void> {
  if (buffer.length === 0) return

  const batch = buffer.splice(0, buffer.length)

  try {
    // Lazy-load the Kinesis client to avoid bundling it unless analytics is used
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    const kinesis = await import('@aws-sdk/client-kinesis' as any) as any
    const { KinesisClient, PutRecordsCommand } = kinesis

    const client = new KinesisClient({ region: AWS_REGION })

    const records = batch.map((event) => ({
      Data: new TextEncoder().encode(JSON.stringify(event)),
      PartitionKey: event.userId ?? event.sessionId,
    }))

    await client.send(new PutRecordsCommand({ StreamName: STREAM_NAME, Records: records }))
  } catch {
    // Silently discard — analytics must never break the app
  }
}

function scheduleFlush(): void {
  if (flushTimer !== null) return
  flushTimer = setTimeout(() => {
    flushTimer = null
    flush()
  }, FLUSH_INTERVAL_MS)
}

// ── Public API ────────────────────────────────────────────────────────────────

/**
 * Track an analytics event. Fire-and-forget — never throws.
 */
export function trackEvent(
  eventType: string,
  data: Record<string, unknown> = {},
): void {
  try {
    const event: AnalyticsEvent = {
      eventType,
      userId: getUserId(),
      timestamp: new Date().toISOString(),
      sessionId: SESSION_ID,
      data,
    }

    buffer.push(event)

    if (buffer.length >= MAX_BATCH_SIZE) {
      if (flushTimer !== null) {
        clearTimeout(flushTimer)
        flushTimer = null
      }
      flush()
    } else {
      scheduleFlush()
    }
  } catch {
    // Never throw from analytics
  }
}
