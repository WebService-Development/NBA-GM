import { lazy, Suspense, useCallback, useState } from 'react'
import Login from './auth/Login'
import AccountMenu from './auth/AccountMenu'
import { useResource } from './api'
import './App.css'

const LeagueApp = lazy(() => import('./league/LeagueApp'))

function App() {
    const [showLogin, setShowLogin] = useState(false)
    const [startingTeam, setStartingTeam] = useState('')
    const [sessionRevision, setSessionRevision] = useState(0)
    const refreshSession = useCallback(() => setSessionRevision(value => value + 1), [])
    const session = useResource('/api/auth/me', sessionRevision)
    const beginLogin = () => setShowLogin(true)

    if (showLogin) {
        return <Login onBack={() => setShowLogin(false)} onSignedIn={() => {
            setShowLogin(false)
            refreshSession()
        }} />
    }

    const account = <AccountMenu session={session} onLogin={beginLogin} onRetry={refreshSession}
        onLogout={() => { setStartingTeam(''); refreshSession() }} />

    return <Suspense fallback={<main><p role="status">대시보드를 불러오는 중입니다.</p></main>}>
        <LeagueApp session={session} account={account} startingTeam={startingTeam}
            onTeamChange={setStartingTeam} onLogin={beginLogin} onSessionExpired={refreshSession} />
    </Suspense>
}

export default App
