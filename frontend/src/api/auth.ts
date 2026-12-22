export type User = { id: number; name: string; email: string }
export type FieldError = { field: string; message: string }
// Error the API answered with: the status (400, 401, 409...) and, on a 400, which fields failed.
// The screens choose the message from status and field. They never show the API text,
// which is in English (or in the server's language).
export class ApiError extends Error {
    status: number
    fieldErrors: FieldError[]
    constructor(status: number, fieldErrors: FieldError[]) {
        super(`API answered ${status}`)
        this.status = status
        this.fieldErrors = fieldErrors
    }
}
function readCookie(name: string): string | null {
    const prefix = `${name}=`
    const cookie = document.cookie.split('; ').find((c) => c.startsWith(prefix))
    return cookie ? decodeURIComponent(cookie.slice(prefix.length)) : null
}
// Every POST must carry the XSRF-TOKEN cookie value in the X-XSRF-TOKEN header (see backend/README.md).
// The API only sets that cookie on a response, so with no cookie yet we make a GET first.
async function csrfToken(): Promise<string> {
    if (!readCookie('XSRF-TOKEN')) {
        await fetch('/api/places')
    }
    return readCookie('XSRF-TOKEN') ?? ''
}
export async function postJson<T>(path: string, body: unknown): Promise<T> {
    const response = await fetch(path, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': await csrfToken() },
        body: JSON.stringify(body),
    })
    if (!response.ok) {
        const problem: { errors?: FieldError[] } = await response.json().catch(() => ({}))
        throw new ApiError(response.status, problem.errors ?? [])
    }
    return response.json()
}
export function register(data: { name: string; email: string; password: string }): Promise<User> {
    return postJson('/api/auth/register', data)
}
export function login(data: { email: string; password: string }): Promise<User> {
    return postJson('/api/auth/login', data)
}