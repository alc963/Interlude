import { createBrowserRouter, RouterProvider } from 'react-router'
import RequireAuth from './auth/RequireAuth'
import useAuth from './hooks/useAuth'
/* pages and layout */
import Layout from './layout'
import Hero from './pages/Hero'
import Login from './pages/Login'
import Signup from './pages/Signup'
import Dashboard from './pages/Dashboard'
import Connect from './pages/Connect'
import Friends from './pages/Friends'
import Settings from './pages/Settings'
import UserProfile from './pages/UserProfile'

function GetHomePage() {
  const { status } = useAuth();
  if(status === 'loading') return null;
  return status === 'authenticated' ? <Dashboard /> : <Hero />;
}

const router = createBrowserRouter([
  {
    path: '/',
    Component: Layout,
    children: [
      { index: true, Component: GetHomePage },
      { path: '/login', Component: Login },
      { path: '/signup', Component: Signup },
      {
        Component: RequireAuth,
        children: [
          { path: '/dashboard', Component: Dashboard },
          { path: '/connect', Component: Connect },
          { path: '/friends', Component: Friends },
          { path: '/settings', Component: Settings },
          { path: '/users/:username', Component: UserProfile }
        ],
      },
    ],
  },
])

export function AppRouter() {
  return <RouterProvider router={router} />;
}
