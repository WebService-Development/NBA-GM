import { lazy, Suspense, useCallback, useState, useSyncExternalStore } from 'react'
import Sidebar from './components/Sidebar'
import Header from './components/Header'
import Dashboard from './pages/Dashboard'
import Players from './pages/Players'
import Trades from './pages/Trades'
import Login from './auth/Login'
import AccountMenu from './auth/AccountMenu'
import { useResource } from './api'
import './App.css'

const LeagueApp = lazy(() => import('./league/LeagueApp'))

function subscribeToHash(listener) {
    window.addEventListener('hashchange', listener)
    return () => window.removeEventListener('hashchange', listener)
}

function isLeagueRoute() {
    return /^#\/league(?:\/|$)/.test(window.location.hash)
}

function App() {
    const [page, setPage] = useState('dashboard')
    const inLeague = useSyncExternalStore(subscribeToHash, isLeagueRoute)
    const [teamId, setTeamId] = useState(null)
    const [revision, setRevision] = useState(0)
    const [sessionRevision, setSessionRevision] = useState(0)
    const refresh = () => setRevision(value => value + 1)
    const refreshSession = useCallback(() => setSessionRevision(value => value + 1), [])
    const session = useResource('/api/auth/me', sessionRevision)
    const teams = useResource('/api/teams')
    const team = teams.data?.find(item => item.id === teamId)
        ?? teams.data?.find(item => item.abbreviation === 'LAL')
        ?? teams.data?.[0]
    const roster = useResource(team ? `/api/teams/${team.id}/players` : null, revision)

    function navigate(next) {
        if (next === 'league') window.location.hash = '/league'
        else {
            if (inLeague) window.location.hash = ''
            setPage(next)
        }
    }

    if (page === 'login' || ((inLeague || page === 'trades') && session.status === 401)) {
        return <Login onBack={() => navigate('dashboard')} onSignedIn={() => {
            refreshSession()
            setPage(page === 'trades' ? 'trades' : 'dashboard')
        }} />
    }

    if (inLeague && session.data) {
        return <Suspense fallback={<main className="content"><p role="status">리그를 불러오는 중입니다.</p></main>}>
            <LeagueApp onExit={() => navigate('dashboard')} onSessionExpired={refreshSession} />
        </Suspense>
    }

    return (
        <div className="app">
            <Sidebar page={page} setPage={navigate} />
            <div className="main-layout">
                <Header team={team} teams={teams.data ?? []} setTeamId={setTeamId} account={
                    <AccountMenu session={session} onLogin={() => setPage('login')} onRetry={refreshSession}
                        onLogout={() => { setPage('dashboard'); refreshSession() }} />
                } />
                <main className="content">
                    {teams.loading && <p role="status">구단 목록을 불러오는 중입니다.</p>}
                    {teams.error && <p role="alert">구단 목록을 불러오지 못했습니다. {teams.error}</p>}
                    {teams.data?.length === 0 && <p role="status">등록된 구단이 없습니다.</p>}
                    {inLeague && session.error && <p role="alert">리그를 열려면 로그인 상태를 확인해 주세요.</p>}
                    {team && page === 'dashboard' && <Dashboard team={team} roster={roster} setPage={setPage} />}
                    {team && page === 'players' && (
                        <Players key={team.id} team={team} teams={teams.data} roster={roster} revision={revision} />
                    )}
                    {page === 'trades' && session.error && <p role="alert">로그인 상태를 확인할 수 없습니다.</p>}
                    {team && page === 'trades' && session.data && (
                        <Trades key={team.id} team={team} teams={teams.data} roster={roster} revision={revision}
                            refresh={refresh} onSessionExpired={refreshSession} />
                    )}
                </main>
            </div>
        </div>
    )
}

export default App
