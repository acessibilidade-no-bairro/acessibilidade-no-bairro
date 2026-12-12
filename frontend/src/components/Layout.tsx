import { Link, Outlet, ScrollRestoration, useLocation } from 'react-router'

export function Layout() {
  const naInicial = useLocation().pathname === '/'

  return (
    <>
      <a className="skip" href="#conteudo">Pular para o conteúdo</a>
      <header>
        <div className="w">
          <Link to="/">
            <img src="/identidade/logo/logo-fundo-claro.svg" alt="Acessibilidade no Bairro" />
          </Link>
          <nav aria-label="Principal">
            {naInicial && (
              <>
                <a className="secao" href="#criterios">O que avaliamos</a>
                <a className="secao" href="#como">Como funciona</a>
              </>
            )}
            <Link to="/entrar">Entrar</Link>
            <Link className="btn" to="/criar-conta">Criar conta</Link>
          </nav>
        </div>
      </header>
      <main id="conteudo" tabIndex={-1}>
        <Outlet />
      </main>
      <div className="tactile" aria-hidden="true" />
      <footer>
        <div className="w">
          <img src="/identidade/logo/logo-fundo-escuro.svg" alt="Acessibilidade no Bairro" />
          <p>Meta de acessibilidade: WCAG 2.2 AA. Mapas: © colaboradores do OpenStreetMap.</p>
        </div>
      </footer>
      <ScrollRestoration />
    </>
  )
}
