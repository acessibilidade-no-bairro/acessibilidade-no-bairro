import { Link } from 'react-router'

export function Aviso({ titulo, texto = 'Esta página ainda está em construção.' }: { titulo: string; texto?: string }) {
  return (
    <section>
      <div className="w">
        <title>{`${titulo} · Acessibilidade no Bairro`}</title>
        <h1>{titulo}</h1>
        <p className="lead">{texto}</p>
        <p><Link to="/">Voltar para a página inicial</Link></p>
      </div>
    </section>
  )
}
