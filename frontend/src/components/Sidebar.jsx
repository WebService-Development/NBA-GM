function Sidebar({ page, setPage }) {
    return (
        <nav className="sidebar" aria-label="주 메뉴">
            <h2>NBA <span>GM</span></h2>
            <p className="menu-title">구단 관리</p>
            <button
                type="button"
                className={page === 'dashboard' ? 'active' : undefined}
                aria-current={page === 'dashboard' ? 'page' : undefined}
                onClick={() => setPage('dashboard')}
            >
                메인 대시보드
            </button>
            <button
                type="button"
                className={page === 'players' ? 'active' : undefined}
                aria-current={page === 'players' ? 'page' : undefined}
                onClick={() => setPage('players')}
            >
                선수단 관리
            </button>
            <button
                type="button"
                className={page === 'trades' ? 'active' : undefined}
                aria-current={page === 'trades' ? 'page' : undefined}
                onClick={() => setPage('trades')}
            >
                트레이드
            </button>
            <button type="button" onClick={() => setPage('league')}>
                리그 모드
            </button>
        </nav>
    )
}

export default Sidebar
