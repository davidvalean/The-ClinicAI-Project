// Illustrated, made-up doctor portraits drawn in SVG (no real photos).
// The same seed (usually the doctor's id) always gives the same face, so a doctor
// looks the same on every page.
// gender ('MALE' / 'FEMALE') and age come from the API (DoctorDto.gender / .age):
// - gender picks the hair styles, facial hair and earrings;
// - age adds grey hair, wrinkles, receding hairlines and makes glasses more likely.
// Without a gender (decorative avatars), it falls back to the first name: Romanian female names end in "a".

const SKIN = ['#fbe0cc', '#f6d1b1', '#f1c3a0', '#e0a77f', '#c98a63', '#a86c48', '#8a5a3c', '#5e3b28']
const HAIR = ['#1d1712', '#2b2118', '#4a3123', '#6b4a2f', '#8a5a33', '#a0703c', '#b5532e', '#d4a85a', '#e6c88a']
const SALT_AND_PEPPER = ['#5f5b57', '#77716b', '#8c8782']
const GREY = ['#a7a7a7', '#bdbdbd', '#d6d6d6', '#e9e9e9']
const BACKGROUND = ['#fde3e6', '#e3eefc', '#e4f5ec', '#fdf1dc', '#ece7fb', '#e0f4f6', '#fbe7d7', '#eef2d9']
const SCRUBS = ['#2f6fb5', '#2a9d8f', '#5b5fc7', '#d62839', '#3d7d4a', '#7a4fb3', '#1f7a8c', '#c2185b']
const CAP_PRINTS = ['#ffffff99', '#ffd16699', '#ffffff55']

const FEMALE_STYLES = ['long', 'bun', 'bob', 'curly', 'ponytail', 'pixie', 'afro', 'braid']
// Big round styles (afro) and very short women's cuts made the sex hard to read, so each list keeps
// shapes that clearly read as male or female at small sizes.
const OLDER_FEMALE_STYLES = ['long', 'bun', 'bob', 'curly', 'ponytail']
const MALE_STYLES = ['short', 'side', 'curly', 'buzz', 'quiff', 'short']
const OLDER_MALE_STYLES = ['short', 'side', 'receding', 'bald', 'buzz', 'receding']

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

function isFemale(gender, firstName) {
  if (gender === 'FEMALE') return true
  if (gender === 'MALE') return false
  return /a$/i.test(String(firstName ?? '').trim())
}

function hairColorFor(random, age) {
  const natural = pick(random, HAIR)
  const roll = random()
  if (age >= 62) return roll < 0.85 ? pick(random, GREY) : pick(random, SALT_AND_PEPPER)
  if (age >= 52) return roll < 0.6 ? pick(random, SALT_AND_PEPPER) : roll < 0.8 ? pick(random, GREY) : natural
  if (age >= 45) return roll < 0.25 ? pick(random, SALT_AND_PEPPER) : natural
  return natural
}

// Everything is decided here, once, from the seed, the gender and the age.
function features(seed, gender, firstName, age) {
  const random = randomFrom(typeof seed === 'number' ? seed : seedFromText(seed))
  const female = isFemale(gender, firstName)
  const years = Number.isFinite(age) ? age : 30 + Math.floor(random() * 25)

  let hairStyle
  if (female) hairStyle = pick(random, years >= 50 ? OLDER_FEMALE_STYLES : FEMALE_STYLES)
  else if (years >= 50 && random() < 0.55) hairStyle = pick(random, OLDER_MALE_STYLES)
  else hairStyle = pick(random, MALE_STYLES)

  const facialHairRoll = random()
  let facialHair = 'none'
  if (!female) {
    if (facialHairRoll < 0.18) facialHair = 'beard'
    else if (facialHairRoll < 0.3) facialHair = 'mustache'
    else if (facialHairRoll < 0.4) facialHair = 'goatee'
    else if (facialHairRoll < 0.5) facialHair = 'stubble'
  }

  const glassesChance = years >= 55 ? 0.6 : years >= 45 ? 0.4 : 0.22
  const glasses = random() < glassesChance ? pick(random, ['round', 'square']) : null

  return {
    female,
    years,
    skin: pick(random, SKIN),
    hairColor: hairColorFor(random, years),
    background: pick(random, BACKGROUND),
    scrubs: pick(random, SCRUBS),
    hairStyle,
    facialHair,
    glasses,
    earrings: female && random() < 0.75,
    freckles: years < 40 && random() < 0.15,
    // A surgical cap now and then; it replaces the top of the hair.
    cap: random() < 0.12 ? { color: pick(random, SCRUBS), print: pick(random, CAP_PRINTS) } : null,
  }
}

// Hair drawn behind the head and the body (long hair, ponytails, afros).
function HairBack({ style, color }) {
  switch (style) {
    case 'long':
      return <path d="M60 110h80v60H60z" fill={color} />
    case 'ponytail':
      return <path d="M128 70c22 6 26 40 12 70-4 8-12 8-12-2 4-22 4-42-6-58z" fill={color} />
    case 'afro':
      return <circle cx="100" cy="82" r="50" fill={color} />
    default:
      return null
  }
}

// Hair drawn over the head.
function HairFront({ style, color }) {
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
      return <path d="M60 104c-4-40 14-58 40-58s44 18 40 58c-4 10-8 14-12 16V92c-10-8-20-12-28-12s-18 4-28 12v28c-4-2-8-6-12-16z" fill={color} />
    case 'curly':
      return (
        <g fill={color}>
          {[64, 76, 90, 104, 118, 132, 70, 130].map((x, i) => (
            <circle key={i} cx={x} cy={i < 6 ? 60 + (i % 2) * 6 : 80} r="14" />
          ))}
        </g>
      )
    case 'ponytail':
      return <path d="M64 90c0-28 16-42 36-42s36 14 36 42c-8-12-20-18-36-18s-28 6-36 18z" fill={color} />
    case 'pixie':
      return <path d="M64 92c-2-30 14-46 38-46 20 0 36 14 34 40-8-8-16-12-26-12-6 6-20 10-30 10-6 0-12 2-16 8z" fill={color} />
    case 'afro':
      return <path d="M66 84c4-20 18-30 34-30s30 10 34 30c-10-8-22-12-34-12s-24 4-34 12z" fill={color} />
    case 'braid':
      return (
        <>
          <path d="M62 96c0-30 16-46 38-46s38 16 38 46c-10-14-24-22-38-22-12 0-22 4-30 12l-2 22c-4-4-6-8-6-12z" fill={color} />
          {[0, 1, 2, 3, 4].map((i) => (
            <ellipse key={i} cx={70 - i} cy={116 + i * 12} rx="8" ry="7" fill={color} stroke="#00000022" strokeWidth="1.5" />
          ))}
        </>
      )
    case 'side':
      return <path d="M66 86c2-22 16-36 34-36 20 0 34 14 34 36-4-6-8-10-14-12-14 4-34 4-54 12z" fill={color} />
    case 'buzz':
      return <path d="M66 88c0-24 14-36 34-36s34 12 34 36c-10-8-22-12-34-12s-24 4-34 12z" fill={color} opacity="0.85" />
    case 'quiff':
      return (
        <>
          <path d="M64 90c0-28 16-42 36-42s36 14 36 42c-6-10-14-16-22-18-12 6-30 8-50 18z" fill={color} />
          <path d="M82 58c6-14 30-16 40-4-8-2-18 0-24 6z" fill={color} />
        </>
      )
    case 'receding':
      return (
        <>
          <path d="M66 94c-2-14 2-24 10-30 2 8 2 18-2 30z" fill={color} />
          <path d="M134 94c2-14-2-24-10-30-2 8-2 18 2 30z" fill={color} />
          <path d="M92 58c4-2 12-2 16 0-4 2-12 2-16 0z" fill={color} />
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

function FacialHair({ type, color }) {
  switch (type) {
    case 'beard':
      return <path d="M68 104c4 26 18 36 32 36s28-10 32-36c-6 10-18 14-32 14s-26-4-32-14z" fill={color} />
    case 'stubble':
      return <path d="M68 104c4 26 18 36 32 36s28-10 32-36c-6 10-18 14-32 14s-26-4-32-14z" fill={color} opacity="0.28" />
    case 'mustache':
      return <path d="M86 114q14-8 28 0q-6 4-14 2q-8 2-14-2z" fill={color} />
    case 'goatee':
      return (
        <>
          <path d="M88 114q12-7 24 0q-6 3-12 2q-6 1-12-2z" fill={color} />
          <path d="M92 124q8 4 16 0q-1 10-8 13q-7-3-8-13z" fill={color} />
        </>
      )
    default:
      return null
  }
}

// Lines that appear with age: forehead from 45, eye bags from 50, smile lines from 58.
function Wrinkles({ age }) {
  if (age < 45) return null
  const line = { stroke: '#00000029', strokeWidth: 1.6, fill: 'none', strokeLinecap: 'round' }
  return (
    <g {...line}>
      <path d="M88 72q12-3 24 0" />
      <path d="M74 94l-5-2M74 99l-5 1M126 94l5-2M126 99l5 1" />
      {age >= 50 && <path d="M81 104q5 3 10 0M109 104q5 3 10 0" />}
      {age >= 58 && <path d="M90 66q10-3 20 0M89 108q-5 7-2 13M111 108q5 7 2 13" />}
    </g>
  )
}

function Glasses({ type }) {
  if (!type) return null
  return (
    <g stroke="#2b2b33" strokeWidth="2.5" fill="#ffffff22">
      {type === 'round' ? (
        <>
          <circle cx="86" cy="97" r="10" />
          <circle cx="114" cy="97" r="10" />
        </>
      ) : (
        <>
          <rect x="75" y="90" width="22" height="15" rx="4" />
          <rect x="103" y="90" width="22" height="15" rx="4" />
        </>
      )}
      <path d="M96 97h8M76 95l-8-3M124 95l8-3" />
    </g>
  )
}

// cover = true fills a non-square box (e.g. a tall card) instead of fitting inside it.
export default function DoctorAvatar({ seed = 1, gender, age, firstName = '', className = 'h-16 w-16', rounded = 'rounded-full', title, cover = false }) {
  const face = features(seed, gender, firstName, age)
  // A cap hides the top of the hair, but long hair, ponytails and braids still show behind it.
  const frontHair = face.cap && !['braid'].includes(face.hairStyle) ? null : face.hairStyle

  return (
    <svg
      viewBox="0 0 200 200"
      preserveAspectRatio={cover ? 'xMidYMid slice' : 'xMidYMid meet'}
      className={`${className} ${rounded} shrink-0`}
      role="img"
      aria-label={title ?? 'Doctor illustration'}
    >
      <rect x="-400" y="-400" width="1000" height="1000" fill={face.background} />
      {!(face.cap && face.hairStyle === 'afro') && <HairBack style={face.hairStyle} color={face.hairColor} />}
      {/* body: white coat, scrubs and stethoscope */}
      <path d="M30 200c4-36 30-56 70-56s66 20 70 56z" fill="#ffffff" />
      <path d="M82 146l18 30 18-30c-6-2-12-3-18-3s-12 1-18 3z" fill={face.scrubs} />
      <path d="M78 148l22 52M122 148l-22 52" stroke="#dfe3ea" strokeWidth="3" />
      <path d="M78 150c-8 16-8 30 2 38" stroke="#4b5563" strokeWidth="4" fill="none" strokeLinecap="round" />
      <path d="M122 150c8 16 8 26 4 34" stroke="#4b5563" strokeWidth="4" fill="none" strokeLinecap="round" />
      <circle cx="126" cy="188" r="7" fill="#9ca3af" stroke="#4b5563" strokeWidth="3" />
      {/* neck and head */}
      <path d="M88 122h24v26c-6 4-18 4-24 0z" fill={face.skin} />
      <ellipse cx="66" cy="100" rx="7" ry="10" fill={face.skin} />
      <ellipse cx="134" cy="100" rx="7" ry="10" fill={face.skin} />
      <ellipse cx="100" cy="96" rx="34" ry="40" fill={face.skin} />
      {face.earrings && (
        <g fill="#e3b341" stroke="#b8891f" strokeWidth="1">
          <circle cx="64" cy="112" r="3.2" />
          <circle cx="136" cy="112" r="3.2" />
        </g>
      )}
      <Wrinkles age={face.years} />
      <FacialHair type={face.facialHair} color={face.hairColor} />
      {frontHair && <HairFront style={frontHair} color={face.hairColor} />}
      {face.cap && (
        <g>
          <path d="M62 88c0-28 16-44 38-44s38 16 38 44c-10-6-24-9-38-9s-28 3-38 9z" fill={face.cap.color} />
          <g fill={face.cap.print}>
            {[78, 94, 110, 124, 86, 102, 118].map((x, i) => (
              <circle key={i} cx={x} cy={i < 4 ? 62 : 74} r="2.6" />
            ))}
          </g>
        </g>
      )}
      {/* face */}
      <path d="M80 86q6-4 12 0M108 86q6-4 12 0" stroke={face.hairColor} strokeWidth="3" fill="none" strokeLinecap="round" />
      <circle cx="86" cy="97" r="3.5" fill="#1f2430" />
      <circle cx="114" cy="97" r="3.5" fill="#1f2430" />
      {face.freckles && (
        <g fill="#9c5b3b66">
          {[
            [80, 108],
            [84, 111],
            [78, 112],
            [120, 108],
            [116, 111],
            [122, 112],
          ].map(([x, y], i) => (
            <circle key={i} cx={x} cy={y} r="1.3" />
          ))}
        </g>
      )}
      <path d="M100 100v10l-4 2" stroke="#00000033" strokeWidth="2.5" fill="none" strokeLinecap="round" />
      <path d="M89 118q11 9 22 0" stroke="#9b3b3b" strokeWidth="3" fill="none" strokeLinecap="round" />
      <Glasses type={face.glasses} />
    </svg>
  )
}
