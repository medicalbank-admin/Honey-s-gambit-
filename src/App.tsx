import { useMemo, useState } from 'react'
import { Chess, type Square } from 'chess.js'
import { ArrowLeftRight, Crown, RotateCcw, Undo2, Volume2, VolumeX, Settings2, Sparkles, Clock3, ChevronDown, Menu, X, Trophy, BookOpen, Users, Zap } from 'lucide-react'

type PieceCode = 'k' | 'q' | 'r' | 'b' | 'n' | 'p'
const pieceSymbols: Record<'w' | 'b', Record<PieceCode, string>> = {
  w: { k: '♔', q: '♕', r: '♖', b: '♗', n: '♘', p: '♙' },
  b: { k: '♚', q: '♛', r: '♜', b: '♝', n: '♞', p: '♟' },
}
const files = ['a','b','c','d','e','f','g','h']
const ranks = [8,7,6,5,4,3,2,1]
const initialGame = () => new Chess()

export default function App() {
  const [game, setGame] = useState(initialGame)
  const [selected, setSelected] = useState<Square | null>(null)
  const [targets, setTargets] = useState<Square[]>([])
  const [orientation, setOrientation] = useState<'w' | 'b'>('w')
  const [sound, setSound] = useState(true)
  const [menuOpen, setMenuOpen] = useState(false)
  const [showSettings, setShowSettings] = useState(false)
  const [mode, setMode] = useState('Local two-player')
  const [difficulty, setDifficulty] = useState('Club')
  const [lastMove, setLastMove] = useState<{from: string; to: string} | null>(null)
  const [notice, setNotice] = useState('White to move')
  const history = game.history({ verbose: true })
  const board = game.board()
  const legalTargets = useMemo(() => new Set(targets), [targets])
  const turn = game.turn()
  const gameOver = game.isGameOver()
  const checkSquare = game.isCheck() ? game.board().flat().findIndex(p => p?.color === turn && p.type === 'k') : -1
  const checkKing = checkSquare >= 0 ? game.board().flat()[checkSquare] : null
  const checkKingSquare = checkKing ? files[checkSquare % 8] + (8 - Math.floor(checkSquare / 8)) : null

  const squares = orientation === 'w'
    ? ranks.flatMap(rank => files.map(file => (file + rank) as Square))
    : [...ranks].reverse().flatMap(rank => [...files].reverse().map(file => (file + rank) as Square))

  function chooseSquare(square: Square) {
    if (gameOver) return
    const piece = game.get(square)
    if (selected && legalTargets.has(square)) {
      try {
        const next = new Chess()
        if (game.history().length) next.loadPgn(game.pgn())
        const move = next.move({ from: selected, to: square, promotion: 'q' })
        setLastMove({ from: move.from, to: move.to })
        setNotice(next.isCheckmate() ? 'Checkmate — a beautiful finish.' : next.isCheck() ? 'Check!' : next.isDraw() ? 'The game is drawn.' : `${next.turn() === 'w' ? 'White' : 'Black'} to move`)
        setGame(next)
      } catch { setNotice('That move is not legal.') }
      setSelected(null); setTargets([])
      return
    }
    if (piece && piece.color === turn) {
      setSelected(square)
      setTargets(game.moves({ square, verbose: true }).map(m => m.to))
    } else {
      setSelected(null); setTargets([])
    }
  }

  function resetGame() {
    setGame(new Chess()); setSelected(null); setTargets([]); setLastMove(null); setNotice('White to move')
  }
  function undoMove() {
    const copy = new Chess()
    if (game.history().length) copy.loadPgn(game.pgn())
    copy.undo()
    setGame(copy); setSelected(null); setTargets([])
    const prev = copy.history({ verbose: true }).slice(-1)[0]
    setLastMove(prev ? { from: prev.from, to: prev.to } : null)
    setNotice(copy.isCheck() ? 'Check!' : `${copy.turn() === 'w' ? 'White' : 'Black'} to move`)
  }
  function flipBoard() { setOrientation(v => v === 'w' ? 'b' : 'w') }

  const movePairs = Array.from({ length: Math.ceil(history.length / 2) }, (_, i) => ({
    number: i + 1, white: history[i * 2]?.san, black: history[i * 2 + 1]?.san,
  }))
  const status = game.isCheckmate() ? 'CHECKMATE' : game.isStalemate() ? 'STALEMATE' : game.isDraw() ? 'DRAW' : game.isCheck() ? 'CHECK' : 'IN PLAY'

  return (
    <main className="app-shell">
      <header className="topbar">
        <button className="mobile-menu icon-button" onClick={() => setMenuOpen(!menuOpen)} aria-label="Open menu">{menuOpen ? <X/> : <Menu/>}</button>
        <a className="brand" href="#"><span className="brand-mark"><Crown size={21}/></span><span><strong>HONEY'S <i>GAMBIT</i></strong><small>LOVE AT FIRST CHECKMATE</small></span></a>
        <nav className={menuOpen ? 'main-nav open' : 'main-nav'}>
          <a className="nav-link active" href="#play">Play</a><a className="nav-link" href="#learn">Learn</a><a className="nav-link" href="#community">Community</a>
          <button className="nav-mobile-close" onClick={() => setMenuOpen(false)}>Close menu</button>
        </nav>
        <div className="top-actions"><button className="quiet-button" onClick={() => setShowSettings(true)}><Settings2 size={16}/> Preferences</button><button className="profile-button"><span>HG</span><ChevronDown size={14}/></button></div>
      </header>

      <section className="welcome-strip">
        <div><span className="eyebrow"><Sparkles size={13}/> THE ART OF THE GAME</span><h1>Every move tells <em>a story.</em></h1><p>A little strategy. A little romance. A timeless game.</p></div>
        <div className="welcome-stats"><div><span>YOUR RATING</span><strong>—</strong><small>Play to get rated</small></div><div><span>GAMES PLAYED</span><strong>{movePairs.length ? '01' : '00'}</strong><small>This session</small></div></div>
      </section>

      <section className="workspace" id="play">
        <aside className="left-rail">
          <div className="rail-heading">YOUR CHESS ROOM <span className="live-dot"/></div>
          <button className="rail-item selected"><span className="rail-icon"><Crown size={17}/></span><span><b>Play chess</b><small>Make your next move</small></span></button>
          <button className="rail-item" onClick={() => setShowSettings(true)}><span className="rail-icon"><Zap size={17}/></span><span><b>Game settings</b><small>Set your style</small></span></button>
          <button className="rail-item" onClick={() => setNotice('Puzzles are coming soon.') }><span className="rail-icon"><Sparkles size={17}/></span><span><b>Daily puzzles</b><small>Coming soon</small></span><span className="soon">SOON</span></button>
          <button className="rail-item" onClick={() => setNotice('Your game archive will appear here.') }><span className="rail-icon"><BookOpen size={17}/></span><span><b>Game archive</b><small>Review your games</small></span></button>
          <div className="rail-card"><span className="rail-card-icon">✦</span><b>Play beautifully.</b><p>Great games are built one thoughtful move at a time.</p><span className="rail-card-foot">HONEY'S GAMBIT · EST. 2026</span></div>
        </aside>

        <section className="board-stage">
          <div className="board-topline"><div><span className="eyebrow">NOW PLAYING</span><h2>Casual game <span className="mode-pill">LOCAL</span></h2></div><button className="text-action" onClick={() => setShowSettings(true)}><Settings2 size={15}/> Game options</button></div>
          <div className="opponent-card"><div className="player-avatar dark"><Crown size={19}/></div><div className="player-info"><b>Black player</b><small>Ready for the challenge</small></div><div className="clock">10:00</div><span className="turn-indicator">{turn === 'b' ? 'TO MOVE' : 'WAITING'}</span></div>
          <div className="board-frame">
            <div className="board-coordinate-top">{(orientation === 'w' ? files : [...files].reverse()).map(f => <span key={f}>{f}</span>)}</div>
            <div className="board-row">
              <div className="rank-labels">{(orientation === 'w' ? ranks : [...ranks].reverse()).map(r => <span key={r}>{r}</span>)}</div>
              <div className="chessboard" role="grid" aria-label="Chess board">
                {squares.map((square) => {
                  const fileIndex = files.indexOf(square[0])
                  const rank = Number(square[1])
                  const isLight = (fileIndex + rank) % 2 === 1
                  const piece = game.get(square)
                  const isTarget = legalTargets.has(square)
                  const isLast = lastMove?.from === square || lastMove?.to === square
                  const isCheck = checkKingSquare === square
                  return <button key={square} role="gridcell" aria-label={`${square} ${piece ? (piece.color === 'w' ? 'white' : 'black') + ' ' + piece.type : 'empty'}`} className={['square', isLight ? 'light' : 'dark-square', selected === square ? 'chosen' : '', isTarget ? 'target' : '', isLast ? 'last-move' : '', isCheck ? 'in-check' : ''].join(' ')} onClick={() => chooseSquare(square)}>
                    {isTarget && !piece && <span className="move-dot"/>}{isTarget && piece && <span className="capture-ring"/>}
                    {piece && <span className={`piece ${piece.color === 'w' ? 'white-piece' : 'black-piece'}`}>{pieceSymbols[piece.color][piece.type as PieceCode]}</span>}
                  </button>
                })}
              </div>
            </div>
            <div className="board-coordinate-bottom">{(orientation === 'w' ? files : [...files].reverse()).map(f => <span key={f}>{f}</span>)}</div>
          </div>
          <div className="opponent-card bottom-player"><div className="player-avatar light-avatar"><span>YOU</span></div><div className="player-info"><b>White player <span className="you-tag">YOU</span></b><small>Playing with intention</small></div><div className="clock active-clock">10:00</div><span className="turn-indicator">{turn === 'w' ? 'TO MOVE' : 'WAITING'}</span></div>
          <div className="board-controls"><button onClick={undoMove} disabled={!history.length}><Undo2 size={16}/> Undo</button><button onClick={flipBoard}><ArrowLeftRight size={16}/> Flip board</button><button onClick={() => setSound(!sound)}>{sound ? <Volume2 size={16}/> : <VolumeX size={16}/>} Sound {sound ? 'on' : 'off'}</button><button className="new-game" onClick={resetGame}><RotateCcw size={16}/> New game</button></div>
        </section>

        <aside className="right-panel">
          <div className="game-status"><span className="status-dot"/><span>{status}</span><span className="status-spacer"/><span className="status-caption">{game.isCheck() ? 'KING UNDER ATTACK' : 'A FRESH BEGINNING'}</span></div>
          <div className="turn-card"><span className="eyebrow">THE NEXT MOVE</span><div className="turn-main"><span className={turn === 'w' ? 'turn-piece white-turn' : 'turn-piece black-turn'}>{turn === 'w' ? '♙' : '♟'}</span><div><b>{gameOver ? 'Game complete' : turn === 'w' ? 'White to play' : 'Black to play'}</b><small>{game.isCheckmate() ? 'Checkmate!' : game.isCheck() ? 'Your king is in check' : 'Take your time. Think ahead.'}</small></div></div><div className="turn-progress"><span style={{width: `${Math.min(100, history.length * 3)}%`}}/></div><div className="turn-meta"><span>MOVE <b>{Math.floor(history.length / 2) + 1}</b></span><span>TURN <b>{turn === 'w' ? 'WHITE' : 'BLACK'}</b></span></div></div>
          <div className="moves-card"><div className="card-heading"><div><span className="eyebrow">THE STORY SO FAR</span><h3>Move history</h3></div><span className="move-count">{history.length} PLY</span></div><div className="move-list">{movePairs.length ? movePairs.map(m => <div className="move-row" key={m.number}><span className="move-number">{String(m.number).padStart(2,'0')}</span><span className="move-white">{m.white || '—'}</span><span className="move-black">{m.black || '—'}</span></div>) : <div className="empty-moves"><span>♙</span><b>Your story begins here.</b><small>Make a move to start the game.</small></div>}</div><div className="moves-footer"><span>STANDARD CHESS</span><span>{history.length ? 'IN PROGRESS' : 'AWAITING FIRST MOVE'}</span></div></div>
          <div className="tip-card"><Sparkles size={16}/><div><b>A little wisdom</b><p>Control the centre, develop your pieces, and keep your king safe.</p></div></div>
        </aside>
      </section>
      <footer className="footer"><span>© 2026 HONEY'S GAMBIT</span><span>MADE FOR THE LOVE OF THE GAME <i>♥</i></span><span>LOVE AT FIRST CHECKMATE</span></footer>

      {showSettings && <div className="modal-backdrop" onClick={() => setShowSettings(false)}><section className="settings-modal" onClick={e => e.stopPropagation()}><div className="modal-head"><div><span className="eyebrow">MAKE IT YOURS</span><h2>Game preferences</h2></div><button className="icon-button" onClick={() => setShowSettings(false)}><X/></button></div><label>GAME MODE<select value={mode} onChange={e => setMode(e.target.value)}><option>Local two-player</option><option>Play vs computer (coming soon)</option><option>Online multiplayer (coming soon)</option></select></label><label>BOARD ORIENTATION<select value={orientation} onChange={e => setOrientation(e.target.value as 'w' | 'b')}><option value="w">White at bottom</option><option value="b">Black at bottom</option></select></label><label>AI STRENGTH<select value={difficulty} onChange={e => setDifficulty(e.target.value)}><option>Beginner</option><option>Club</option><option>Advanced</option><option>Expert</option></select><small>Computer play will be enabled in a later release.</small></label><button className="modal-save" onClick={() => setShowSettings(false)}>Save preferences</button></section></div>}
      {gameOver && <div className="result-toast"><Trophy size={17}/><span>{game.isCheckmate() ? `${turn === 'w' ? 'Black' : 'White'} wins by checkmate` : 'The game has ended'}</span><button onClick={resetGame}>Play again</button></div>}
      <div className="sr-only" aria-live="polite">{notice}</div>
    </main>
  )
}