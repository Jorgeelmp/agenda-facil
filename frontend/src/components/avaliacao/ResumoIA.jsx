import { useCallback } from 'react'
import { Icon, Loading } from '../ui'
import { useApiResource } from '../../hooks/useApiResource'
import { iaApi } from '../../services/api'

export function ResumoIA({ prestadorId }) {
  const carregar = useCallback((options) => iaApi.resumoAvaliacoes(prestadorId, options), [prestadorId])
  const { data, loading } = useApiResource(carregar, `resumo-ia:${prestadorId}`)

  if (loading) return <div className="ai-panel"><Loading>Resumindo as opiniões dos clientes…</Loading></div>
  if (!data) return null
  const classificados = data.positivos + data.neutros + data.negativos
  if (!data.resumo && classificados === 0) return null

  return (
    <div className="ai-panel" aria-label="Resumo das opiniões gerado por IA">
      <span className="ai-panel__label"><Icon name="sparkles" size="sm" />Resumo das opiniões</span>
      {data.resumo ? <p>{data.resumo}</p> : <p className="subtle">{data.aviso}</p>}
      {classificados > 0 && (
        <div className="tags">
          <span className="badge badge--done">{data.positivos} {data.positivos === 1 ? 'positivo' : 'positivos'}</span>
          <span className="badge">{data.neutros} {data.neutros === 1 ? 'neutro' : 'neutros'}</span>
          <span className="badge badge--danger">{data.negativos} {data.negativos === 1 ? 'negativo' : 'negativos'}</span>
        </div>
      )}
      <span className="cell-sub">Gerado por IA com base nos comentários mais recentes.</span>
    </div>
  )
}

const SENTIMENTOS = {
  POSITIVO: { rotulo: 'Positivo', classe: 'badge--done' },
  NEUTRO: { rotulo: 'Neutro', classe: '' },
  NEGATIVO: { rotulo: 'Negativo', classe: 'badge--danger' },
}

export function SentimentoBadge({ sentimento }) {
  const info = SENTIMENTOS[sentimento]
  if (!info) return null
  return <span className={`badge ${info.classe}`} title="Classificado por IA">{info.rotulo}</span>
}
