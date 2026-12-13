import { Link } from 'react-router'

export function Notice({ title, text = 'Esta página ainda está em construção.' }: { title: string; text?: string }) {
  return (
    <section>
      <div className="w">
        <title>{`${title} · Acessibilidade no Bairro`}</title>
        <h1>{title}</h1>
        <p className="lead">{text}</p>
        <p><Link to="/">Voltar para a página inicial</Link></p>
      </div>
    </section>
  )
}
