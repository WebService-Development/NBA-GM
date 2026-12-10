import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { requestJson } from '../api';
import { useTeamLogos } from '../components/TeamLogo.jsx';

const selectedStorage = 'nba-gm-league-selected-save';
const GameContext = createContext(null);

const messages = {
  400: '입력값을 확인하고 다시 시도하세요.',
  401: '로그인 세션이 만료됐습니다. 다시 로그인해 주세요.',
  404: '선택한 저장이나 기록을 찾을 수 없습니다.',
  409: '현재 게임 상태에서 진행할 수 없는 작업입니다. 시즌 단계와 구단 조건을 확인하세요.',
  423: '다른 작업을 저장하고 있습니다. 끝난 뒤 다시 시도하세요.',
};

async function fetchLeague(path, options = {}) {
  try {
    return await requestJson(path.replace(/^\/api\//, '/api/league/'), options);
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    if (!error.status) throw new Error('게임 서버에 연결할 수 없습니다.');
    if (!/[가-힣]/.test(error.message) && messages[error.status]) error.message = messages[error.status];
    throw error;
  }
}

export function GameProvider({ children, onSessionExpired, practice }) {
  const storageKey = practice ? 'nba-gm-practice-selected-save' : selectedStorage;
  const [selected, setSelected] = useState(() => localStorage.getItem(storageKey));
  const [snapshot, setSnapshot] = useState(null);
  const [saves, setSaves] = useState([]);
  const [teams, setTeams] = useState([]);
  const [catalog, setCatalog] = useState(null);
  const [loading, setLoading] = useState(true);
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState('');
  const [loadError, setLoadError] = useState('');
  const [revision, setRevision] = useState(0);
  const locked = useRef(false);
  const selection = useRef(selected);
  const loadVersion = useRef(0);

  const request = useCallback(async (path, options) => {
    try {
      return await fetchLeague(path, options);
    } catch (error) {
      if (error.status === 401) onSessionExpired();
      throw error;
    }
  }, [onSessionExpired]);

  const club = useCallback(code => teams.find(team => team.code === code)?.name || code || '—', [teams]);
  const api = useCallback((path, options) => {
    if (path.startsWith('/api/')) return request(path, options);
    if (!selected) return Promise.reject(new Error('게임 저장을 먼저 선택하세요.'));
    return request(`/api/saves/${selected}${path}`, options);
  }, [request, selected]);

  const refresh = useCallback(async id => {
    const version = ++loadVersion.current;
    const base = `/api/saves/${id}`;
    const [game, dashboard, finances] = await Promise.all([
      request(base), request(`${base}/season`), request(`${base}/market/finances`),
    ]);
    if (selection.current === id && version === loadVersion.current) {
      setSnapshot({ game, dashboard, finances });
      setLoadError('');
    }
    return game.save;
  }, [request]);

  const initialize = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const [clubs, savedGames, mode] = await Promise.all([
        request('/api/teams'), request('/api/saves'), request('/api/catalog'),
      ]);
      setTeams(clubs);
      const available = savedGames.filter(save => Boolean(save.practice) === practice);
      setSaves(available);
      setCatalog(mode);
      if (selection.current && !available.some(save => save.id === selection.current)) {
        selection.current = null;
        localStorage.removeItem(storageKey);
        setSelected(null);
        setSnapshot(null);
      }
      if (selection.current) await refresh(selection.current);
    } catch (error) {
      setLoadError(error.message);
    } finally {
      setLoading(false);
    }
  }, [practice, refresh, request, storageKey]);

  useEffect(() => { initialize(); }, [initialize]);

  function selectGame(id) {
    if (locked.current) return false;
    selection.current = id;
    localStorage.setItem(storageKey, id);
    setSelected(id);
    setSnapshot(null);
    setLoadError('');
    setMessage('');
    refresh(id).catch(error => {
      if (selection.current === id) setLoadError(error.message);
    });
    return true;
  }

  async function createGame(teamCode) {
    if (locked.current) return null;
    locked.current = true;
    setPending(true);
    setMessage('');
    try {
      const save = await request('/api/saves', { method: 'POST', body: { teamCode, practice } });
      setSaves(current => [save, ...current.filter(item => item.id !== save.id)]);
      selection.current = save.id;
      localStorage.setItem(storageKey, save.id);
      setSelected(save.id);
      setSnapshot(null);
      try { await refresh(save.id); }
      catch (error) { setLoadError(error.message); }
      return save;
    } finally {
      locked.current = false;
      setPending(false);
    }
  }

  async function mutate(path, options = {}) {
    if (locked.current) throw new Error(messages[423]);
    locked.current = true;
    setPending(true);
    setMessage('');
    try {
      const result = await api(path, { method: 'POST', ...options });
      setRevision(value => value + 1);
      try {
        const updated = await refresh(selected);
        setSaves(current => current.map(save => save.id === selected ? updated : save));
      } catch {
        setMessage('작업은 저장됐습니다. 대시보드 정보를 읽지 못했으니 새로고침하세요.');
      }
      return result;
    } catch (error) {
      setMessage(error.message);
      throw error;
    } finally {
      locked.current = false;
      setPending(false);
    }
  }

  return <GameContext.Provider value={{
    ...snapshot, selected, teams, club, catalog, saves, loading, loadError, message, busy: pending,
    revision, api, mutate, selectGame, createGame, retry: initialize, clearMessage: () => setMessage(''),
  }}>{children}</GameContext.Provider>;
}

export function useGame() {
  return useContext(GameContext);
}

export function useClubLogos() {
  const save = useGame()?.game?.save;
  const logoOf = useTeamLogos();
  return code => (save?.logoUrl && code === save.teamCode ? save.logoUrl : logoOf(code));
}
