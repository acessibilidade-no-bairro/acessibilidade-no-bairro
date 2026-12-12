import type { RouteObject } from 'react-router'
import { Layout } from './components/Layout'
import { Aviso } from './pages/Aviso'
import { Inicial } from './pages/Inicial'

export const rotas: RouteObject[] = [
  {
    element: <Layout />,
    children: [
      { path: '/', element: <Inicial /> },
      { path: '/mapa', element: <Aviso key="mapa" titulo="Mapa" /> },
      { path: '/entrar', element: <Aviso key="entrar" titulo="Entrar" /> },
      { path: '/criar-conta', element: <Aviso key="criar" titulo="Criar conta" /> },
      { path: '*', element: <Aviso key="404" titulo="Página não encontrada" texto="O endereço não existe." /> },
    ],
  },
]
