import { useState } from 'react'
import { formatSalary, requestJson, useResource } from '../api'
import { playerName } from '../league/names'

function TradePlayers({ title, roster, selected, onChange, disabled }) {
    return (
        <section className="panel">
            <h3>{title}</h3>
            {roster.loading && <p role="status">선수단을 불러오는 중입니다.</p>}
            {roster.error && <p role="alert">{roster.error}</p>}
            {roster.data?.length === 0 && <p>선택할 수 있는 선수가 없습니다.</p>}
            {roster.data?.length > 0 && (
                <ul className="trade-roster">
                    {roster.data.map(player => (
                        <li key={player.id}>
                            <label>
                                <input type="checkbox" checked={selected.includes(player.id)}
                                    onChange={() => onChange(player.id)} disabled={disabled} />
                                <span><strong>{playerName(player)}</strong><small>{player.position} · 능력치 {player.rating}</small></span>
                                <span>{formatSalary(player.salary)}</span>
                            </label>
                        </li>
                    ))}
                </ul>
            )}
        </section>
    )
}

function TradeHistory({ entries, team }) {
    if (entries.loading) return <p role="status">거래 기록을 불러오는 중입니다.</p>
    if (entries.error) return <p role="alert">{entries.error}</p>
    if (!entries.data?.length) return <p>아직 체결된 트레이드가 없습니다.</p>

    return (
        <ul className="trade-history">
            {entries.data.map(trade => {
                const partnerName = trade.teamId === team.id ? trade.partnerTeamName : trade.teamName
                const sent = trade.movements.filter(move => move.fromTeamId === team.id).map(playerName)
                const received = trade.movements.filter(move => move.fromTeamId !== team.id).map(playerName)
                return (
                    <li key={trade.id}>
                        <strong>{partnerName}</strong>
                        <time dateTime={trade.tradedAt}>{new Date(trade.tradedAt).toLocaleDateString('ko-KR')}</time>
                        <p>보낸 선수 {sent.join(', ')}</p>
                        <p>받은 선수 {received.join(', ')}</p>
                    </li>
                )
            })}
        </ul>
    )
}

function Trades({ team, teams, roster, revision, refresh, onSessionExpired }) {
    const [partnerId, setPartnerId] = useState('')
    const [outgoing, setOutgoing] = useState([])
    const [incoming, setIncoming] = useState([])
    const [preview, setPreview] = useState(null)
    const [message, setMessage] = useState('')
    const [error, setError] = useState('')
    const [busy, setBusy] = useState(false)
    const partner = teams.find(item => item.id === Number(partnerId))
    const partnerRoster = useResource(partner ? `/api/teams/${partner.id}/players` : null, revision)
    const entries = useResource(`/api/trades?teamId=${team.id}`, revision)
    const selectedOutgoing = roster.data?.filter(player => outgoing.includes(player.id)).map(player => player.id) ?? []
    const selectedIncoming = partnerRoster.data?.filter(player => incoming.includes(player.id)).map(player => player.id) ?? []

    function clearFeedback() {
        setPreview(null)
        setMessage('')
        setError('')
    }

    function toggle(setSelected, id) {
        clearFeedback()
        setSelected(ids => ids.includes(id) ? ids.filter(item => item !== id) : [...ids, id])
    }

    async function submit(execute) {
        clearFeedback()
        setBusy(true)
        try {
            const data = await requestJson(execute ? '/api/trades' : '/api/trades/preview', {
                body: {
                    teamId: team.id,
                    partnerTeamId: partner.id,
                    outgoingPlayerIds: selectedOutgoing,
                    incomingPlayerIds: selectedIncoming
                }
            })
            if (execute) {
                setOutgoing([])
                setIncoming([])
                setMessage(`${partner.name}와의 트레이드가 체결됐습니다.`)
                refresh()
            } else {
                setPreview(data)
            }
        } catch (problem) {
            setError(problem.message)
            if (problem.status === 401) onSessionExpired()
            if (problem.status === 409) refresh()
        } finally {
            setBusy(false)
        }
    }

    const canSubmit = partner && selectedOutgoing.length > 0 && selectedIncoming.length > 0 && !busy

    if (entries.status === 401) {
        return <button className="primary-button" onClick={onSessionExpired}>다시 로그인</button>
    }

    return (
        <>
            <div className="page-title">
                <h1>트레이드</h1>
                <p>상대 구단과 교환할 선수를 선택하세요.</p>
            </div>
            <label className="field trade-partner">
                상대 구단
                <select value={partnerId} disabled={busy} onChange={event => {
                    setPartnerId(event.target.value)
                    setIncoming([])
                    clearFeedback()
                }}>
                    <option value="">상대 구단 선택</option>
                    {teams.filter(item => item.id !== team.id).map(item => (
                        <option key={item.id} value={item.id}>{item.name}</option>
                    ))}
                </select>
            </label>
            <div className="trade-grid">
                <TradePlayers title={`보낼 선수 · ${team.name}`} roster={roster} selected={outgoing}
                    onChange={id => toggle(setOutgoing, id)} disabled={busy} />
                {partner && (
                    <TradePlayers title={`받을 선수 · ${partner.name}`} roster={partnerRoster} selected={incoming}
                        onChange={id => toggle(setIncoming, id)} disabled={busy} />
                )}
            </div>
            <section className="panel trade-review">
                <h3>거래 제안</h3>
                <p>보낼 선수 {selectedOutgoing.length}명 · 받을 선수 {selectedIncoming.length}명</p>
                {preview && (
                    <>
                        <p className={preview.allowed ? 'win' : 'loss'} role="status">
                            {preview.allowed ? '체결 가능한 거래입니다.' : '거래 조건을 확인하세요.'}
                        </p>
                        <ul className="trade-impacts">
                            {[preview.team, preview.partner].map(item => (
                                <li key={item.teamId}>{item.teamName} · {item.rosterSize}명 · 총연봉 {formatSalary(item.payroll)}</li>
                            ))}
                        </ul>
                        {preview.reasons.length > 0 && <ul className="loss">{preview.reasons.map(reason => <li key={reason}>{reason}</li>)}</ul>}
                    </>
                )}
                {message && <p className="win" role="status">{message}</p>}
                {error && <p className="loss" role="alert">{error}</p>}
                <div className="actions">
                    <button className="secondary-button" disabled={!canSubmit} onClick={() => submit(false)}>거래 평가</button>
                    <button className="primary-button" disabled={!canSubmit} onClick={() => submit(true)}>트레이드 제안</button>
                </div>
            </section>
            <section className="panel">
                <h3>최근 트레이드</h3>
                <TradeHistory entries={entries} team={team} />
            </section>
        </>
    )
}

export default Trades
