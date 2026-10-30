export interface FieldError {
  field: string
  message: string
}

/** Thrown when the backend rejects a request. `fieldErrors` is populated for 400 validation responses. */
export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: FieldError[]

  constructor(status: number, message: string, fieldErrors: FieldError[] = []) {
    super(message)
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

export interface CreateLinkRequest {
  originalUrl: string
  /** ISO-8601 local date-time, e.g. 2027-01-01T00:00:00, or null for a link that never expires */
  expiryDate: string | null
}

/** The backend's `LinkResponse`, returned by `POST /api/links`. */
export interface LinkResponse {
  shortCode: string
  shortUrl: string
  originalUrl: string
  /** ISO-8601 local date-time, or null for a link that never expires */
  expiryDate: string | null
}

/** RFC 9457 Problem Details, the format of every error response. `errors` is only present on validation failures. */
interface ProblemDetail {
  title?: string
  status?: number
  detail?: string
  errors?: FieldError[]
}

export async function createLink(request: CreateLinkRequest): Promise<LinkResponse> {
  let res: Response
  try {
    res = await fetch('/api/links', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(request),
    })
  } catch {
    throw new ApiError(0, "Couldn't reach the server. Is the backend running?")
  }

  if (res.ok) return (await res.json()) as LinkResponse

  // Not every failure is guaranteed to be Problem Details (e.g. a proxy error page), so fall back to a generic message
  const problem: ProblemDetail | null = await res.json().catch(() => null)
  const fieldErrors = Array.isArray(problem?.errors) ? problem.errors : []
  const message =
    fieldErrors[0]?.message ?? problem?.detail ?? problem?.title ?? `Something went wrong (${res.status})`
  throw new ApiError(res.status, message, fieldErrors)
}
