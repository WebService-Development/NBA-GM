import { useState } from 'react'
import { register, signIn } from './client'
import './Login.css'

function Login({ onBack, onSignedIn }) {
    const [showPassword, setShowPassword] = useState(false)
    const [creatingAccount, setCreatingAccount] = useState(false)
    const [username, setUsername] = useState('')
    const [busy, setBusy] = useState(false)
    const [error, setError] = useState('')
    const [message, setMessage] = useState('')

    function switchMode() {
        setCreatingAccount(value => !value)
        setShowPassword(false)
        setError('')
        setMessage('')
    }

    async function handleSubmit(event) {
        event.preventDefault()
        if (busy) return
        const form = event.currentTarget
        const values = new FormData(form)
        const password = values.get('password')
        setError('')
        setMessage('')
        if (creatingAccount && password !== values.get('confirmation')) {
            setError('비밀번호가 일치하지 않습니다.')
            return
        }
        setBusy(true)
        try {
            if (creatingAccount) {
                await register(username, password)
                form.reset()
                setShowPassword(false)
                setCreatingAccount(false)
                setMessage('계정이 만들어졌습니다. 로그인해 주세요.')
            } else {
                await signIn(username, password)
                onSignedIn()
            }
        } catch (problem) {
            setError(problem.message)
        } finally {
            setBusy(false)
        }
    }

    return (
        <main className="login-page">
            <section className="panel login-card" aria-labelledby="login-heading">
                <div className="login-brand">NBA <span>GM</span></div>
                <h1 id="login-heading">{creatingAccount ? '회원가입' : '로그인'}</h1>

                <form key={creatingAccount} className="login-form" method="post" onSubmit={handleSubmit}
                    aria-busy={busy}>
                    <label className="field">
                        {creatingAccount ? '아이디' : '아이디 또는 기존 이메일'}
                        <input type="text" name="username" autoComplete="username" value={username}
                            onChange={event => setUsername(event.target.value)}
                            pattern={creatingAccount ? '[A-Za-z0-9_]{4,20}' : undefined}
                            maxLength={creatingAccount ? 20 : 254} disabled={busy} required />
                        {creatingAccount && <span>영문·숫자·밑줄로 4~20자</span>}
                    </label>
                    <div className="field">
                        <label htmlFor="login-password">비밀번호</label>
                        <div className="login-password">
                            <input id="login-password" name="password" type={showPassword ? 'text' : 'password'}
                                autoComplete={creatingAccount ? 'new-password' : 'current-password'}
                                minLength={creatingAccount ? 6 : undefined} maxLength={creatingAccount ? 64 : 128}
                                disabled={busy} required />
                            <button type="button" aria-pressed={showPassword} aria-controls="login-password"
                                onClick={() => setShowPassword(value => !value)}>
                                비밀번호 표시
                            </button>
                        </div>
                    </div>
                    {creatingAccount && (
                        <label className="field">
                            비밀번호 확인
                            <input type="password" name="confirmation" autoComplete="new-password"
                                maxLength={64} disabled={busy} required />
                            <span>비밀번호는 6~64자, UTF-8 기준 72바이트 이하여야 합니다.</span>
                        </label>
                    )}
                    {error && <p className="loss" role="alert">{error}</p>}
                    {message && <p className="win" role="status">{message}</p>}
                    <button className="primary-button" type="submit" disabled={busy}>
                        {busy ? '처리 중…' : creatingAccount ? '계정 만들기' : '로그인'}
                    </button>
                </form>

                <div className="login-actions">
                    <button className="secondary-button" type="button" onClick={switchMode} disabled={busy}>
                        {creatingAccount ? '로그인 화면' : '회원가입'}
                    </button>
                    <button className="secondary-button" type="button" onClick={onBack} disabled={busy}>
                        대시보드로 돌아가기
                    </button>
                </div>
            </section>
        </main>
    )
}

export default Login
