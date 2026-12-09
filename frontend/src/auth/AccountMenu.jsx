import { useState } from 'react'
import { signOut } from './client'

function AccountMenu({ session, onLogin, onLogout, onRetry }) {
    const [error, setError] = useState('')
    const [busy, setBusy] = useState(false)

    async function logout() {
        setError('')
        setBusy(true)
        try {
            await signOut()
            onLogout()
        } catch (problem) {
            setError(problem.message)
        } finally {
            setBusy(false)
        }
    }

    return (
        <div className="account-controls">
            {session.loading ? <span role="status">계정 확인 중…</span>
                : session.data ? <>
                    <span>{session.data.username}</span>
                    <button className="secondary-button" type="button" onClick={logout} disabled={busy}>로그아웃</button>
                </>
                : session.status === 401
                    ? <button className="secondary-button" type="button" onClick={onLogin}>로그인</button>
                    : <button className="secondary-button" type="button" onClick={onRetry}>계정 연결 다시 시도</button>}
            {error && <span className="loss" role="alert">{error}</span>}
        </div>
    )
}

export default AccountMenu
