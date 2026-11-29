import { test } from 'node:test'
import assert from 'node:assert/strict'
import { parseRecognizedText, rankCandidates } from './recognition.ts'
import { parseCardId } from '../domain/model.ts'
import type { CardSummary } from '../domain/model.ts'

function card(id: string, name: string, collectorNumber: string, setTotal: number): CardSummary {
  const cardId = parseCardId(id)
  if (cardId === null) throw new Error('Invalid test card ID')
  return {
    id: cardId,
    name,
    setId: 'base1',
    setName: 'Base Set',
    collectorNumber,
    imageUrl: null,
    variants: ['NORMAL'],
    prices: [],
    setTotal,
  }
}

test('OCR parser extracts a Portuguese card name and corrects zero-like collector digits', () => {
  const parsed = parseRecognizedText('Charizard\nHP 120\nO4 / 1O2\nFraqueza x2')

  assert.equal(parsed.name, 'Charizard')
  assert.equal(parsed.collectorNumber, '04')
  assert.equal(parsed.setTotal, 102)
})

test('OCR parser strips inline stage and PS/HP suffix and ignores evolution/illustrator noise', () => {
  const parsed1 = parseRecognizedText('BÁSICO Mew ex PS 180\n151/165')
  assert.equal(parsed1.name, 'Mew ex')
  assert.equal(parsed1.collectorNumber, '151')
  assert.equal(parsed1.setTotal, 165)

  const parsed2 = parseRecognizedText('ESTÁGIO 1\nEvolui de Charmander\nIlust. Ken Sugimori\n©2023 Pokémon\nCharmeleon\n00l / l65')
  assert.equal(parsed2.name, 'Charmeleon')
  assert.equal(parsed2.collectorNumber, '001')
  assert.equal(parsed2.setTotal, 165)

  const parsed3 = parseRecognizedText('Pikachu\nPS 60\nTG05/TG30')
  assert.equal(parsed3.collectorNumber, 'TG05')
  assert.equal(parsed3.setTotal, 30)
})

test('candidate ranking puts exact, accent-insensitive, and OCR-typo-tolerant matches first', () => {
  const exact = card('base1-4', 'Charizard', '4', 102)
  const wrongCard = card('base1-5', 'Charmeleon', '4', 101)
  const ranked = rankCandidates(parseRecognizedText('Charizard\n4/102'), [wrongCard, exact])
  assert.deepEqual(ranked.map((candidate) => candidate.id), [exact.id, wrongCard.id])

  const typoRanked = rankCandidates(parseRecognizedText('Charlzard\n4/102'), [wrongCard, exact])
  assert.equal(typoRanked[0]?.id, exact.id)

  const flabebe = card('sv1-74', 'Flabébé', '74', 165)
  const other = card('sv1-75', 'Outro', '74', 165)
  const accentRanked = rankCandidates(parseRecognizedText('Flabebe\n074/165'), [other, flabebe])
  assert.equal(accentRanked[0]?.id, flabebe.id)
})
