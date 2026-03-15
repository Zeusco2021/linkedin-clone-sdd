import { Outlet } from 'react-router-dom'
import Navbar from './Navbar'

export default function MainLayout() {
  return (
    <div className="min-h-screen bg-linkedin-bg">
      <Navbar />
      <main className="pt-14">
        <Outlet />
      </main>
    </div>
  )
}
