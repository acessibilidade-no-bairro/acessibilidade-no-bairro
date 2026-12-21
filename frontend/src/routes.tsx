import type { RouteObject } from 'react-router'
import { Layout } from './components/Layout'
import { Home } from './pages/Home'
import { NewPlacePage } from './pages/NewPlacePage'
import { Notice } from './pages/Notice'
import {MapPage} from "./pages/MapPage.tsx";
import { SignInPage } from './pages/SignInPage'
import { SignUpPage } from './pages/SignUpPage'

export const routes: RouteObject[] = [
  {
    element: <Layout />,
    children: [
      { path: '/', element: <Home /> },
      { path: '/mapa', element: <MapPage /> },
      { path: '/lugares/novo', element: <NewPlacePage /> },
      { path: '/entrar', element: <SignInPage /> },
      { path: '/criar-conta', element: <SignUpPage /> },
      { path: '*', element: <Notice key="404" title="Página não encontrada" text="O endereço não existe." /> },
    ],
  },
]
