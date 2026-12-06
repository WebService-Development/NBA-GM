import { formatSalary } from '../api'

function Dashboard({ team, roster, setPage }) {
    const players = roster.data
    const average = players?.length
        ? Math.round(players.reduce((total, player) => total + player.rating, 0) / players.length)
        : '—'
    const payroll = players?.reduce((total, player) => total + player.salary, 0)

    return (
        <>
            <div className="page-title">
                <h1>메인 대시보드</h1>
                <p>{team.name} 선수단 현황</p>
            </div>
            <div className="stats-grid">
                <div className="stat-card">
                    <p>컨퍼런스</p>
                    <h2>{team.conference === 'EAST' ? '동부' : '서부'}</h2>
                </div>
                <div className="stat-card">
                    <p>선수단</p>
                    <h2>{players ? `${players.length}명` : '—'}</h2>
                </div>
                <div className="stat-card">
                    <p>평균 능력치</p>
                    <h2>{average}</h2>
                </div>
                <div className="stat-card">
                    <p>총연봉</p>
                    <h2>{payroll == null ? '—' : formatSalary(payroll)}</h2>
                </div>
            </div>
            {roster.loading && <p role="status">선수단을 불러오는 중입니다.</p>}
            {roster.error && <p role="alert">{roster.error}</p>}
            <section className="panel next-action">
                <h3>구단 관리</h3>
                <div className="actions">
                    <button className="secondary-button" onClick={() => setPage('players')}>선수단 확인</button>
                    <button className="primary-button" onClick={() => setPage('trades')}>트레이드 열기</button>
                </div>
            </section>
        </>
    )
}

export default Dashboard
