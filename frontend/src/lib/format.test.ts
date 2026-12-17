import { describe, expect, it } from 'vitest'
import { bandOf, describeContribution, money, pct } from './format'

describe('format helpers', () => {
  it('mapeia scores para as mesmas faixas da API', () => {
    expect(bandOf(0.1)).toBe('LOW')
    expect(bandOf(0.3)).toBe('MEDIUM')
    expect(bandOf(0.7)).toBe('HIGH')
    expect(bandOf(null)).toBeNull()
  })

  it('explica contribuições em log-odds em linguagem simples', () => {
    expect(describeContribution(Math.log(3))).toBe('aumenta a chance ×3.0')
    expect(describeContribution(-Math.log(2))).toBe('reduz a chance ×2.0')
    expect(describeContribution(0.01)).toBe('sem efeito real')
  })

  it('formata dinheiro (USD) e porcentagens', () => {
    expect(money(1234.5)).toBe('$1,234.50')
    expect(pct(0.8123, 1)).toBe('81.2%')
  })
})
