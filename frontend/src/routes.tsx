import type { RouteObject } from 'react-router'
import { Layout } from './components/Layout'
import { Home } from './pages/Home'
import { Notice } from './pages/Notice'
import {MapPage} from "./pages/MapPage.tsx";

export const routes: RouteObject[] = [
  {
    element: <Layout />,
    children: [
      { path: '/', element: <Home /> },
      { path: '/mapa', element: <MapPage /> },
      { path: '/entrar', element: <Notice key="sign-in" title="Entrar" /> },
      { path: '/criar-conta', element: <Notice key="sign-up" title="Criar conta" /> },
      { path: '*', element: <Notice key="404" title="Página não encontrada" text="O endereço não existe." /> },
    ],
  },
]
