import { useState } from 'react'
import { formatSalary, useResource } from '../api'
import { playerName } from '../league/names'

function Players({ team, teams, roster, revision }) {
    const [search, setSearch] = useState('')
    const [position, setPosition] = useState('')
    const [teamFilter, setTeamFilter] = useState(String(team.id))
    const [sort, setSort] = useState('rating')
    const [direction, setDirection] = useState('')

    const query = new URLSearchParams({ sort })
    if (search.trim()) query.set('name', search.trim())
    if (position) query.set('position', position)
    if (teamFilter) query.set('teamId', teamFilter)
    if (direction) query.set('direction', direction)
    const results = useResource(`/api/players?${query}`, revision)
    const players = roster.data
    const average = players?.length
        ? Math.round(players.reduce((sum, player) => sum + player.rating, 0) / players.length)
        : '—'
    const payroll = players?.reduce((sum, player) => sum + player.salary, 0)

    return (
        <>
            <div className="page-title">
                <h1>선수단 관리</h1>
                <p>구단별 선수의 능력치와 연봉을 비교하세요.</p>
            </div>
            <div className="stats-grid player-stats">
                <div className="stat-card"><p>내 구단</p><h2>{players ? `${players.length}명` : '—'}</h2></div>
                <div className="stat-card"><p>평균 능력치</p><h2>{average}</h2></div>
                <div className="stat-card"><p>총연봉</p><h2>{payroll == null ? '—' : formatSalary(payroll)}</h2></div>
            </div>
            <div className="filters">
                <input type="search" aria-label="선수 이름 검색" placeholder="선수 이름 검색 (한글·영문)"
                    value={search} onChange={event => setSearch(event.target.value)} />
                <select aria-label="구단 필터" value={teamFilter} onChange={event => setTeamFilter(event.target.value)}>
                    <option value="">전체 구단</option>
                    {teams.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}
                </select>
                <select aria-label="포지션" value={position} onChange={event => setPosition(event.target.value)}>
                    <option value="">전체 포지션</option>
                    {['PG', 'SG', 'SF', 'PF', 'C'].map(item => <option key={item}>{item}</option>)}
                </select>
                <select aria-label="정렬 기준" value={sort} onChange={event => setSort(event.target.value)}>
                    <option value="rating">능력치</option>
                    <option value="potential">잠재력</option>
                    <option value="salary">연봉</option>
                    <option value="age">나이</option>
                    <option value="name">이름</option>
                </select>
                <select aria-label="정렬 방향" value={direction} onChange={event => setDirection(event.target.value)}>
                    <option value="">기본 방향</option>
                    <option value="asc">오름차순</option>
                    <option value="desc">내림차순</option>
                </select>
            </div>
            {results.error && <p className="feedback error" role="alert">{results.error}</p>}
            <div className="table-panel" role="region" aria-label="선수 목록" tabIndex={0}>
                <table>
                    <thead>
                        <tr><th>선수</th><th>포지션</th><th>나이</th><th>능력치</th><th>잠재력</th><th>연봉</th></tr>
                    </thead>
                    <tbody>
                        {results.data?.map(player => (
                            <tr key={player.id}>
                                <td><strong>{playerName(player)}</strong>{player.teamName && <small>{player.teamName}</small>}</td>
                                <td>{player.position}</td>
                                <td>{player.age}</td>
                                <td><span className={player.rating >= 90 ? 'rating high' : 'rating'}>{player.rating}</span></td>
                                <td>{player.potential}</td>
                                <td>{formatSalary(player.salary)}</td>
                            </tr>
                        ))}
                        {results.data?.length === 0 && <tr><td colSpan={6}>검색 결과가 없습니다.</td></tr>}
                    </tbody>
                </table>
            </div>
            {results.loading && <p className="result-count" role="status">선수를 불러오는 중입니다.</p>}
            {results.data && <p className="result-count" role="status">총 {results.data.length}명의 선수</p>}
        </>
    )
}

export default Players
