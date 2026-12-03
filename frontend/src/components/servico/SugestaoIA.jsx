import { useState } from 'react'
import { Alert } from '../Alert'
import { Icon } from '../ui'
import { iaApi } from '../../services/api'
import { moeda } from './formatos'

export default function SugestaoIA({ nome, descricao, onAplicar }) {
  const [sugestao, setSugestao] = useState(null)
  const [aplicados, setAplicados] = useState([])
  const [carregando, setCarregando] = useState(false)
  const [erro, setErro] = useState(null)

  async function sugerir() {
    if (!nome.trim() || carregando) return
    setCarregando(true)
    setErro(null)
    try {
      setSugestao(await iaApi.sugerirServico({ nome: nome.trim(), descricao: descricao.trim() || null }))
      setAplicados([])
    } catch (err) {
      setErro(err)
      setSugestao(null)
    } finally {
      setCarregando(false)
    }
  }

  function aplicar(item, campos) {
    onAplicar(campos)
    setAplicados((atuais) => [...atuais, item])
  }

  const referencia = sugestao?.referencia
  const vazia = sugestao && !sugestao.categorias.length && !sugestao.descricao && !referencia
  const botaoAplicar = (item, rotulo, campos) => (
    <button type="button" className="btn btn--secondary btn--sm" onClick={() => aplicar(item, campos)} disabled={aplicados.includes(item)}>
      {aplicados.includes(item) ? <><Icon name="check" size="sm" />Aplicado</> : rotulo}
    </button>
  )

  return (
    <div className="ai-assist">
      <div className="ai-assist__bar">
        <button type="button" className="btn btn--secondary btn--sm" onClick={sugerir} disabled={!nome.trim() || carregando}>
          <Icon name="sparkles" size="sm" />{carregando ? 'Consultando a IA…' : sugestao ? 'Sugerir de novo' : 'Sugerir com IA'}
        </button>
        <span className="field__help">Categorias, descrição, duração e preço a partir do nome. Você revisa antes de salvar.</span>
      </div>
      {erro && <Alert message={erro.message} errors={erro.errors} />}
      {sugestao && (
        <div className="ai-panel" aria-live="polite">
          {sugestao.aviso && <Alert type="warning" message={sugestao.aviso} />}
          {vazia && <p className="subtle">Nenhuma sugestão para este nome. Tente descrever melhor o serviço.</p>}
          {sugestao.categorias.length > 0 && (
            <div className="ai-panel__item">
              <div>
                <span className="ai-panel__label">Categorias sugeridas</span>
                <div className="tags">{sugestao.categorias.map((c) => <span className="tag" key={c.id}>{c.nome}</span>)}</div>
              </div>
              {botaoAplicar('categorias', 'Marcar', { categoriaIds: sugestao.categorias.map((c) => c.id) })}
            </div>
          )}
          {sugestao.descricao && (
            <div className="ai-panel__item">
              <div>
                <span className="ai-panel__label">Descrição sugerida</span>
                <p>{sugestao.descricao}</p>
              </div>
              {botaoAplicar('descricao', 'Usar texto', { descricao: sugestao.descricao.slice(0, 500) })}
            </div>
          )}
          {referencia && (
            <div className="ai-panel__item">
              <div>
                <span className="ai-panel__label">{referencia.criterio} ({referencia.quantidade})</span>
                <p>
                  Duração média de <strong>{referencia.duracaoMediaMinutos} min</strong> e preço médio de <strong>{moeda.format(referencia.precoMedio)}</strong>
                  {referencia.precoMinimo !== referencia.precoMaximo && <span className="subtle"> · de {moeda.format(referencia.precoMinimo)} a {moeda.format(referencia.precoMaximo)}</span>}
                </p>
              </div>
              {botaoAplicar('referencia', 'Usar valores', { duracaoMinutos: String(referencia.duracaoMediaMinutos), preco: String(referencia.precoMedio) })}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
