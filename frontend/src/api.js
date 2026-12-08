import { useEffect, useState } from 'react'

// 서버가 내려준 XSRF-TOKEN 쿠키 값을 쓰기 요청 헤더에 담는다 (Spring Security CSRF 보호)
function csrfToken() {
    return document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/)?.[1]
}

export async function requestJson(path, { body, signal, method } = {}) {
    const httpMethod = method ?? (body ? 'POST' : 'GET')
    const headers = {}
    if (body) headers['Content-Type'] = 'application/json'
    if (httpMethod !== 'GET') {
        if (!csrfToken()) await fetch('/api/auth/csrf')
        headers['X-XSRF-TOKEN'] = decodeURIComponent(csrfToken() ?? '')
    }
    const response = await fetch(path, {
        method: httpMethod,
        headers,
        body: body ? JSON.stringify(body) : undefined,
        signal
    })
    if (response.status === 204) return null // 로그아웃처럼 본문이 없는 성공 응답
    const data = await response.json().catch(() => null)
    if (!response.ok || data === null) {
        const error = new Error(data?.message || '서버 응답을 확인할 수 없습니다.')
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
                if (!controller.signal.aborted) setSnapshot({ path, revision, error: error.message })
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
