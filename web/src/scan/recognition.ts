import type { CardSummary } from '../domain/model.ts'

export interface ParsedCardText {
  name: string | null
  collectorNumber: string | null
  setTotal: number | null
  rawText: string
}

export type RecognitionResult =
  | { kind: 'recognized'; parsed: ParsedCardText }
  | { kind: 'unavailable'; message: string }

const NUMBER_WITH_TOTAL = /(?:^|[^\w/])((?:[A-Z]{2})?[0-9oOlI]{1,3})\s*[/|]\s*(?:[A-Z]{2})?([0-9oOlI]{1,4})(?!\w)/i
const STAGE_OR_LABEL = /^(?:B[ÁA]SICO|STAGE\s*[12]?|EST[ÁA]GIO\s*[12]?|TREINADOR|ENERGIA|TRAINER|ENERGY|HP\s*\d+|PS\s*\d+)\s*$/i
const INLINE_STAGE_PREFIX = /^(?:B[ÁA]SICO|STAGE\s*[12]?|EST[ÁA]GIO\s*[12]?|TREINADOR|TRAINER)\s+/i
const TRAILING_HP_SUFFIX = /\s+(?:HP|PS)\s*\d+\s*$/i
const NOISE_LINE = /^(?:fraqueza|resist[êe]ncia|recuo|regra|evolui\s+de|evolves\s+from|ilust\.?|illus\.?|©|\(c\)|20\d\d\s+pok[ée]mon)/i

function fixOcrDigits(value: string): string {
  const prefix = value.match(/^[A-Z]{2}/i)?.[0]?.toUpperCase() ?? ''
  const digits = value.slice(prefix.length).replace(/[oO]/g, '0').replace(/[lI]/g, '1')
  return prefix + digits
}

function cleanNameLine(line: string): string {
  return line
    .replace(INLINE_STAGE_PREFIX, '')
    .replace(TRAILING_HP_SUFFIX, '')
    .trim()
}

export function parseRecognizedText(rawText: string): ParsedCardText {
  const lines = rawText.split(/\r?\n/).map((line) => line.trim()).filter(Boolean)
  const numberMatch = lines.map((line) => NUMBER_WITH_TOTAL.exec(line)).find((match) => match !== null)
  const collectorNumber = numberMatch?.[1] ? fixOcrDigits(numberMatch[1]) : null
  const setTotal = numberMatch?.[2] ? Number(fixOcrDigits(numberMatch[2])) : NaN

  let name: string | null = null
  for (const line of lines) {
    if (STAGE_OR_LABEL.test(line) || NUMBER_WITH_TOTAL.test(line) || /^\d+$/.test(line) || NOISE_LINE.test(line)) {
      continue
    }
    const cleaned = cleanNameLine(line)
    if (cleaned && /[\p{L}]{2,}/u.test(cleaned) && !NOISE_LINE.test(cleaned)) {
      name = cleaned
      break
    }
  }

  return {
    name,
    collectorNumber,
    setTotal: Number.isSafeInteger(setTotal) && setTotal > 0 ? setTotal : null,
    rawText,
  }
}

function normalizeNumber(value: string): string {
  return value.replace(/^0+/, '') || '0'
}

function normalizeText(value: string): string {
  return value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLocaleLowerCase('pt-BR')
    .trim()
}

function levenshtein(a: string, b: string): number {
  if (a === b) return 0
  if (!a.length) return b.length
  if (!b.length) return a.length
  const prev = Array.from({ length: b.length + 1 }, (_, i) => i)
  for (let i = 1; i <= a.length; i++) {
    let diag = prev[0] ?? 0
    prev[0] = i
    for (let j = 1; j <= b.length; j++) {
      const temp = prev[j] ?? 0
      const cost = a[i - 1] === b[j - 1] ? 0 : 1
      prev[j] = Math.min(temp + 1, (prev[j - 1] ?? 0) + 1, diag + cost)
      diag = temp
    }
  }
  return prev[b.length] ?? b.length
}

export function rankCandidates(parsed: ParsedCardText, cards: CardSummary[]): CardSummary[] {
  const score = (card: CardSummary): number => {
    let points = 0
    if (parsed.collectorNumber !== null && normalizeNumber(parsed.collectorNumber) === normalizeNumber(card.collectorNumber)) points += 4
    if (parsed.setTotal !== null && parsed.setTotal === card.setTotal) points += 6
    if (parsed.name !== null) {
      const recognized = normalizeText(parsed.name)
      const catalog = normalizeText(card.name)
      if (recognized === catalog) {
        points += 4
      } else if (recognized.includes(catalog) || catalog.includes(recognized)) {
        points += 2
      } else {
        const dist = levenshtein(recognized, catalog)
        const maxLen = Math.max(recognized.length, catalog.length)
        if (maxLen >= 4 && dist <= Math.max(1, Math.floor(maxLen * 0.25))) {
          points += 3
        }
      }
    }
    return points
  }
  return cards.toSorted((left, right) => score(right) - score(left))
}

export async function recognizePhoto(photo: Blob): Promise<RecognitionResult> {
  try {
    const [{ createWorker }, { default: workerPath }, features] = await Promise.all([
      import('tesseract.js'),
      import('tesseract.js/dist/worker.min.js?url'),
      import('wasm-feature-detect'),
    ])
    const corePath = (await features.relaxedSimd())
      ? (await import('tesseract.js-core/tesseract-core-relaxedsimd-lstm.wasm.js?url')).default
      : (await features.simd())
        ? (await import('tesseract.js-core/tesseract-core-simd-lstm.wasm.js?url')).default
        : (await import('tesseract.js-core/tesseract-core-lstm.wasm.js?url')).default
    const worker = await createWorker('por', undefined, {
      workerPath: new URL(workerPath, window.location.href).href,
      corePath: new URL(corePath, window.location.href).href,
      langPath: new URL('./tessdata', window.location.href).href,
    })
    try {
      const result = await worker.recognize(photo)
      const text = result.data.text.trim()
      if (text === '') return { kind: 'unavailable', message: 'Não foi possível ler texto nesta foto. Tente outra imagem ou busque manualmente.' }
      return { kind: 'recognized', parsed: parseRecognizedText(text) }
    } finally {
      await worker.terminate()
    }
  } catch {
    return { kind: 'unavailable', message: 'O reconhecimento local não está disponível agora. Busque a carta pelo nome ou número.' }
  }
}
