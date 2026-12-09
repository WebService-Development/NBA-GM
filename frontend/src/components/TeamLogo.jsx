import { useState } from 'react'
import { useResource } from '../api'

function TeamLogo({ src, code, className }) {
    const [failed, setFailed] = useState(null)
    const showImage = src && failed !== src

    return (
        <span className={showImage ? `${className} has-logo` : className}>
            {showImage
                ? <img src={src} alt={`${code} 로고`} onError={() => setFailed(src)} />
                : code}
        </span>
    )
}

export function useTeamLogos() {
    const teams = useResource('/api/teams')
    return code => teams.data?.find(team => team.abbreviation === code)?.logoUrl
}

export default TeamLogo
