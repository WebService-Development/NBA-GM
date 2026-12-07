import { useEffect, useState } from 'react'

export async function requestJson(path, { body, signal } = {}) {
    const response = await fetch(path, {
        method: body ? 'POST' : 'GET',
        headers: body ? { 'Content-Type': 'application/json' } : undefined,
        body: body ? JSON.stringify(body) : undefined,
        signal
    })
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
