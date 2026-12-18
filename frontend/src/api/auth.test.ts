import { afterEach, expect, test, vi } from 'vitest'
import { login } from './auth'
afterEach(() => {
    vi.unstubAllGlobals()
    document.cookie = 'XSRF-TOKEN=; max-age=0' // deletes the cookie between tests
})
const user = { id: 1, name: 'Maria', email: 'maria@example.com' }
const credentials = { email: 'maria@example.com', password: 'segredo123' }
test('sends the CSRF token from the cookie in the header', async () => {
    document.cookie = 'XSRF-TOKEN=abc123'
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify(user), { status: 200 }))
    vi.stubGlobal('fetch', fetchMock)
    expect(await login(credentials)).toEqual(user)
    const [path, options] = fetchMock.mock.calls[0]
    expect(path).toBe('/api/auth/login')
    expect(options.headers['X-XSRF-TOKEN']).toBe('abc123')
})
test('asks the API for a token first when there is no cookie yet', async () => {
    const fetchMock = vi.fn(async (path: string, _init?: RequestInit) => {
        if (path === '/api/places') {
            document.cookie = 'XSRF-TOKEN=fresh' // what the browser does with the API's Set-Cookie
            return new Response('[]', { status: 200 })
        }
        return new Response(JSON.stringify(user), { status: 200 })
    })
    vi.stubGlobal('fetch', fetchMock)
    await login(credentials)
    expect(fetchMock.mock.calls[0][0]).toBe('/api/places')
    expect(fetchMock.mock.calls[1][1]?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'fresh' })
})
test('turns an error answer into an ApiError with status and fields', async () => {
    document.cookie = 'XSRF-TOKEN=abc123'
    const problem = { status: 400, errors: [{ field: 'email', message: 'must not be blank' }] }
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify(problem), { status: 400 })))
    await expect(login(credentials)).rejects.toMatchObject({
        status: 400,
        fieldErrors: [{ field: 'email', message: 'must not be blank' }],
    })
})