import TeamLogo from './TeamLogo'

function Header({ team, teams, setTeamId, account }) {
    return (
        <header className="top-header">
            <div className="team-info">
                <TeamLogo className="team-logo" src={team?.logoUrl} code={team?.abbreviation ?? 'GM'} />
                <div>
                    <span>현재 구단</span>
                    <strong>{team?.name ?? 'NBA GM'}</strong>
                </div>
            </div>
            {team && (
                <label className="field">
                    관리 구단
                    <select value={team.id} onChange={event => setTeamId(Number(event.target.value))}>
                        {teams.map(item => <option key={item.id} value={item.id}>{item.name}</option>)}
                    </select>
                </label>
            )}
            {account}
        </header>
    )
}

export default Header
