import { requestJson } from '../api'

export function signIn(username, password) {
    return requestJson('/api/auth/login', { body: { username, password } })
}

export function register(username, password) {
    return requestJson('/api/auth/signup', { body: { username, password } })
}

export function signOut() {
    return requestJson('/api/auth/logout', { method: 'POST' })
}
