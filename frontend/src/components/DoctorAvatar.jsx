// Illustrated, made-up doctor portraits drawn in SVG (no real photos).
// The same seed (usually the doctor's id) always gives the same face, so a doctor
// looks the same on every page. Female first names (ending in "a") get longer hair styles.

const SKIN = ['#f9d7c0', '#f1c3a0', '#e0a77f', '#c98a63', '#a86c48', '#7d4e33']
const HAIR = ['#2b2118', '#4a3123', '#6b4a2f', '#a0703c', '#d4a85a', '#8c8c8c', '#3b3b45']
const BACKGROUND = ['#fde3e6', '#e3eefc', '#e4f5ec', '#fdf1dc', '#ece7fb', '#e0f4f6']
const SCRUBS = ['#2f6fb5', '#2a9d8f', '#5b5fc7', '#d62839', '#3d7d4a']

// Small deterministic pseudo-random generator (mulberry32), seeded with a number.
function randomFrom(seed) {
  let state = (Number(seed) * 2654435761) >>> 0 || 1
  return () => {
    state = (state + 0x6d2b79f5) >>> 0
    let t = state
    t = Math.imul(t ^ (t >>> 15), t | 1)
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61)
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

function pick(random, list) {
  return list[Math.floor(random() * list.length)]
}

function seedFromText(text) {
  return [...String(text)].reduce((sum, ch) => (sum * 31 + ch.charCodeAt(0)) >>> 0, 7)
}

function Hair({ style, color }) {
  switch (style) {
    case 'long':
      return (
        <>
          <path d="M58 92c0-34 18-52 42-52s42 18 42 52v58c-10 6-22 8-30 8V96H88v62c-8 0-20-2-30-8z" fill={color} />
          <path d="M64 88c4-24 18-36 36-36s32 12 36 36c-14-10-34-14-52-10-8 2-14 6-20 10z" fill={color} />
        </>
      )
    case 'bun':
      return (
        <>
          <circle cx="100" cy="40" r="15" fill={color} />
          <path d="M64 92c0-26 16-42 36-42s36 16 36 42c-10-14-24-20-36-20s-26 6-36 20z" fill={color} />
        </>
      )
    case 'bob':
      return (
        <path d="M60 104c-4-40 14-58 40-58s44 18 40 58c-4 10-8 14-12 16V92c-10-8-20-12-28-12s-18 4-28 12v28c-4-2-8-6-12-16z" fill={color} />
      )
    case 'curly':
      return (
        <g fill={color}>
          {[64, 76, 90, 104, 118, 132, 70, 130].map((x, i) => (
            <circle key={i} cx={x} cy={i < 6 ? 60 + (i % 2) * 6 : 80} r="14" />
          ))}
        </g>
      )
    case 'side':
      return (
        <>
          <path d="M66 86c2-22 16-36 34-36 20 0 34 14 34 36-4-6-8-10-14-12-14 4-34 4-54 12z" fill={color} />
        </>
      )
    case 'bald':
      return (
        <>
          <path d="M66 92c-2-8 0-14 4-18v20z" fill={color} />
          <path d="M134 92c2-8 0-14-4-18v20z" fill={color} />
        </>
      )
    default: // short
      return <path d="M64 90c0-28 16-42 36-42s36 14 36 42c-6-10-14-16-22-18-12 6-30 8-50 18z" fill={color} />
  }
}

// cover = true fills a non-square box (e.g. a tall card) instead of fitting inside it.
export default function DoctorAvatar({ seed = 1, firstName = '', className = 'h-16 w-16', rounded = 'rounded-full', title, cover = false }) {
  const random = randomFrom(typeof seed === 'number' ? seed : seedFromText(seed))
  const female = /a$/i.test(firstName.trim())

  const skin = pick(random, SKIN)
  const hairColor = pick(random, HAIR)
  const background = pick(random, BACKGROUND)
  const scrubs = pick(random, SCRUBS)
  const hairStyle = female ? pick(random, ['long', 'bun', 'bob', 'curly']) : pick(random, ['short', 'side', 'bald', 'curly', 'short'])
  const glasses = random() < 0.3
  const beard = !female && random() < 0.3

  return (
    <svg
      viewBox="0 0 200 200"
      preserveAspectRatio={cover ? 'xMidYMid slice' : 'xMidYMid meet'}
      className={`${className} ${rounded} shrink-0`}
      role="img"
      aria-label={title ?? 'Doctor illustration'}
    >
      <rect x="-400" y="-400" width="1000" height="1000" fill={background} />
      {/* hair that falls behind the shoulders */}
      {hairStyle === 'long' && <path d="M60 110h80v60H60z" fill={hairColor} />}
      {/* body: white coat, scrubs and stethoscope */}
      <path d="M30 200c4-36 30-56 70-56s66 20 70 56z" fill="#ffffff" />
      <path d="M82 146l18 30 18-30c-6-2-12-3-18-3s-12 1-18 3z" fill={scrubs} />
      <path d="M78 148l22 52M122 148l-22 52" stroke="#dfe3ea" strokeWidth="3" />
      <path d="M78 150c-8 16-8 30 2 38" stroke="#4b5563" strokeWidth="4" fill="none" strokeLinecap="round" />
      <path d="M122 150c8 16 8 26 4 34" stroke="#4b5563" strokeWidth="4" fill="none" strokeLinecap="round" />
      <circle cx="126" cy="188" r="7" fill="#9ca3af" stroke="#4b5563" strokeWidth="3" />
      {/* neck and head */}
      <path d="M88 122h24v26c-6 4-18 4-24 0z" fill={skin} />
      <ellipse cx="66" cy="100" rx="7" ry="10" fill={skin} />
      <ellipse cx="134" cy="100" rx="7" ry="10" fill={skin} />
      <ellipse cx="100" cy="96" rx="34" ry="40" fill={skin} />
      {beard && <path d="M68 104c4 26 18 36 32 36s28-10 32-36c-6 10-18 14-32 14s-26-4-32-14z" fill={hairColor} />}
      <Hair style={hairStyle} color={hairColor} />
      {/* face */}
      <path d="M80 86q6-4 12 0M108 86q6-4 12 0" stroke={hairColor} strokeWidth="3" fill="none" strokeLinecap="round" />
      <circle cx="86" cy="97" r="3.5" fill="#1f2430" />
      <circle cx="114" cy="97" r="3.5" fill="#1f2430" />
      <path d="M100 100v10l-4 2" stroke="#00000033" strokeWidth="2.5" fill="none" strokeLinecap="round" />
      <path d="M89 118q11 9 22 0" stroke="#9b3b3b" strokeWidth="3" fill="none" strokeLinecap="round" />
      {glasses && (
        <g stroke="#2b2b33" strokeWidth="2.5" fill="#ffffff22">
          <circle cx="86" cy="97" r="10" />
          <circle cx="114" cy="97" r="10" />
          <path d="M96 97h8" />
        </g>
      )}
    </svg>
  )
}
