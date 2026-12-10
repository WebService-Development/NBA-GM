import { useEffect, useState } from 'react'

function csrfToken() {
    return document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/)?.[1]
}

export async function requestJson(path, { body, signal, method } = {}) {
    const httpMethod = method ?? (body ? 'POST' : 'GET')
    const headers = {}
    const isForm = body instanceof FormData
    if (body && !isForm) headers['Content-Type'] = 'application/json'
    if (httpMethod !== 'GET') {
        if (!csrfToken()) await fetch('/api/auth/csrf', { signal, cache: 'no-store' })
        headers['X-XSRF-TOKEN'] = decodeURIComponent(csrfToken() ?? '')
    }
    const response = await fetch(path, {
        method: httpMethod,
        headers,
        body: isForm ? body : body ? JSON.stringify(body) : undefined,
        signal
    })
    if (response.status === 204) return null
    const data = await response.json().catch(() => null)
    if (!response.ok || data === null) {
        const error = new Error(data?.message || data?.detail || '서버 응답을 확인할 수 없습니다.')
        error.status = response.status
        throw error
    }
    return data
}

export function useResource(path, revision = 0) {
    const [snapshot, setSnapshot] = useState(null)

    useEffect(() => {
        if (!path) return
        const controller = new AbortController()
        requestJson(path, { signal: controller.signal })
            .then(data => {
                if (!controller.signal.aborted) setSnapshot({ path, revision, data })
            })
            .catch(error => {
                if (!controller.signal.aborted) setSnapshot({ path, revision, error: error.message, status: error.status })
            })
        return () => controller.abort()
    }, [path, revision])

    if (path && (snapshot?.path !== path || snapshot.revision !== revision)) {
        return { loading: true }
    }
    return path ? snapshot : {}
}

const dollars = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 })
export const formatSalary = amount => dollars.format(amount)
