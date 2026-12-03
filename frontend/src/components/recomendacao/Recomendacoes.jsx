import { useCallback } from 'react'
import { Link } from 'react-router-dom'
import { Icon } from '../ui'
import { formatarData, formatarNota } from '../avaliacao/formatos'
import { moeda } from '../servico/formatos'
import { useApiResource } from '../../hooks/useApiResource'
import { iaApi } from '../../services/api'

const linkAgendar = (item) => `/dashboard/prestadores/${item.prestadorId}?servico=${item.servicoId}`

export function LembretesReagendamento({ lembretes }) {
  if (!lembretes?.length) return null
  return (
    <section className="card">
      <div className="card__header">
        <div><h2>Hora de agendar de novo?</h2><p>Serviços que você costuma repetir e ainda não marcou.</p></div>
      </div>
      <ul className="compact-list">
        {lembretes.map((item) => (
          <li key={item.servicoId}>
            <span className="compact-list__date"><Icon name="refresh" /></span>
            <div className="compact-list__body">
              <strong>{item.servicoNome}</strong>
              <span>{item.nomeNegocio} · costuma ser a cada {item.intervaloMedioDias} dias · último em {formatarData(`${item.ultimoAtendimento}T00:00`)}</span>
            </div>
            <Link className="btn btn--secondary btn--sm" to={linkAgendar(item)} aria-label={`Agendar ${item.servicoNome} em ${item.nomeNegocio}`}>Agendar</Link>
          </li>
        ))}
      </ul>
    </section>
  )
}

export function ServicosRecomendados({ servicos }) {
  if (!servicos?.length) return null
  return (
    <section className="stack" aria-labelledby="recomendados-titulo">
      <div>
        <h2 id="recomendados-titulo">Recomendados para você</h2>
        <p className="subtle">Com base nos seus agendamentos e nas notas dos clientes.</p>
      </div>
      <div className="grid-cards">{servicos.map((item) => <CardRecomendado key={item.servicoId} item={item} isCliente />)}</div>
    </section>
  )
}

export function ServicosSimilares({ prestadorId, isCliente }) {
  const carregar = useCallback((options) => iaApi.similares(prestadorId, options), [prestadorId])
  const { data } = useApiResource(carregar, `similares:${prestadorId}`)
  if (!data?.length) return null
  return (
    <section className="stack" aria-labelledby="similares-titulo">
      <div>
        <h2 id="similares-titulo">Parecidos em outros negócios</h2>
        <p className="subtle">Serviços das mesmas categorias, priorizando os mais bem avaliados.</p>
      </div>
      <div className="grid-cards">{data.map((item) => <CardRecomendado key={item.servicoId} item={item} isCliente={isCliente} />)}</div>
    </section>
  )
}

function CardRecomendado({ item, isCliente }) {
  return (
    <article className="entity-card">
      <div className="entity-card__top">
        <div>
          <Link className="entity-card__eyebrow" to={`/dashboard/prestadores/${item.prestadorId}`}>{item.nomeNegocio}</Link>
          <h3>{item.servicoNome}</h3>
        </div>
        {item.notaMedia !== null && (
          <span className="rating-inline" aria-label={`Nota média ${formatarNota(item.notaMedia)} de 5`}>
            <Icon name="star" /><strong>{formatarNota(item.notaMedia)}</strong>({item.totalAvaliacoes})
          </span>
        )}
      </div>
      <p className="ai-reason"><Icon name="sparkles" size="sm" />{item.motivo}</p>
      <div className="tags">{item.categorias.map((nome) => <span className="tag" key={nome}>{nome}</span>)}</div>
      <div className="entity-card__footer">
        <div>
          <div className="price">{moeda.format(item.preco)}</div>
          <span className="duration"><Icon name="clock" size="sm" />{item.duracaoMinutos} min</span>
        </div>
        <Link className={`btn ${isCliente ? 'btn--primary' : 'btn--secondary'}`} to={linkAgendar(item)}
          aria-label={`${isCliente ? 'Agendar' : 'Ver horários de'} ${item.servicoNome} em ${item.nomeNegocio}`}>
          {isCliente ? 'Agendar' : 'Ver horários'}
        </Link>
      </div>
    </article>
  )
}
