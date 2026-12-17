import assert from 'node:assert/strict'
import { test } from 'node:test'
import { cardArtworkSources, cardArtworkUrl, initialArtworkAttempt, nextArtworkAttempt } from './card-artwork.ts'

test('card artwork tries the primary image then the fallback once', () => {
  const sources = cardArtworkSources({
    imageUrl: 'https://assets.tcgdex.net/pt/swsh/swsh3/136/high.webp',
    fallbackImageUrl: 'https://tcgplayer-cdn.tcgplayer.com/product/1_400w.jpg',
  })

  assert.deepEqual(sources, {
    primary: 'https://assets.tcgdex.net/pt/swsh/swsh3/136/high.webp',
    fallback: 'https://tcgplayer-cdn.tcgplayer.com/product/1_400w.jpg',
  })
  assert.equal(initialArtworkAttempt(sources), 'primary')
  assert.equal(cardArtworkUrl(sources, 'primary'), sources.primary)
  assert.equal(nextArtworkAttempt(sources, 'primary'), 'fallback')
  assert.equal(cardArtworkUrl(sources, 'fallback'), sources.fallback)
  assert.equal(nextArtworkAttempt(sources, 'fallback'), 'failed')
  assert.equal(cardArtworkUrl(sources, 'failed'), null)
})

test('card artwork uses a fallback as the primary image when the primary is missing', () => {
  const sources = cardArtworkSources({ imageUrl: null, fallbackImageUrl: 'https://tcgplayer-cdn.tcgplayer.com/product/1_400w.jpg' })

  assert.deepEqual(sources, { primary: null, fallback: 'https://tcgplayer-cdn.tcgplayer.com/product/1_400w.jpg' })
  assert.equal(initialArtworkAttempt(sources), 'fallback')
  assert.equal(cardArtworkUrl(sources, 'fallback'), sources.fallback)
  assert.equal(nextArtworkAttempt(sources, 'fallback'), 'failed')
})

test('card artwork ignores blank and duplicate fallback URLs', () => {
  assert.deepEqual(cardArtworkSources({ imageUrl: 'https://example.com/a.webp' }), {
    primary: 'https://example.com/a.webp',
    fallback: null,
  })
  assert.deepEqual(cardArtworkSources({ imageUrl: '   ', fallbackImageUrl: '' }), { primary: null, fallback: null })
  assert.deepEqual(cardArtworkSources({ imageUrl: 'https://example.com/a.webp', fallbackImageUrl: 'https://example.com/a.webp' }), {
    primary: 'https://example.com/a.webp',
    fallback: null,
  })
  assert.equal(initialArtworkAttempt({ primary: null, fallback: null }), 'failed')
})
