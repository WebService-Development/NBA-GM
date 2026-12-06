import { useState } from 'react'
import Sidebar from './components/Sidebar'
import Header from './components/Header'
import Dashboard from './pages/Dashboard'
import Players from './pages/Players'
import Trades from './pages/Trades'
import { useResource } from './api'
import './App.css'

function App() {
    const [page, setPage] = useState('dashboard')
    const [teamId, setTeamId] = useState(null)
    const [revision, setRevision] = useState(0)
    const refresh = () => setRevision(value => value + 1)
    const teams = useResource('/api/teams')
    const team = teams.data?.find(item => item.id === teamId)
        ?? teams.data?.find(item => item.abbreviation === 'LAL')
        ?? teams.data?.[0]
    const roster = useResource(team ? `/api/teams/${team.id}/players` : null, revision)

    return (
        <div className="app">
            <Sidebar page={page} setPage={setPage} />
            <div className="main-layout">
                <Header team={team} teams={teams.data ?? []} setTeamId={setTeamId} />
                <main className="content">
                    {teams.loading && <p role="status">구단 목록을 불러오는 중입니다.</p>}
                    {teams.error && <p role="alert">구단 목록을 불러오지 못했습니다. {teams.error}</p>}
                    {teams.data?.length === 0 && <p role="status">등록된 구단이 없습니다.</p>}
                    {team && page === 'dashboard' && <Dashboard team={team} roster={roster} setPage={setPage} />}
                    {team && page === 'players' && (
                        <Players key={team.id} team={team} teams={teams.data} roster={roster} revision={revision} />
                    )}
                    {team && page === 'trades' && (
                        <Trades key={team.id} team={team} teams={teams.data} roster={roster} revision={revision} refresh={refresh} />
                    )}
                </main>
            </div>
        </div>
    )
}

export default App
