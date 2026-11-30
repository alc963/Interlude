import { Link } from 'react-router'
import PageTitle from '../components/PageTitle'

export default function Hero() {

  return (
    <section className="flex flex-1 flex-col items-center justify-center gap-4 px-6 text-center">
      <PageTitle />
      <h1 className="text-5xl font-bold tracking-tight">Interlude</h1>
      <p className="max-w-md text-muted">Interlude aims to give listeners an automatic music diary that tracks and visualizes their listening history over time, while using that history and time of day to recommend new music and resurface older songs that fit what they want to hear right now.</p>
      <Link to="/signup" className="btn-primary px-8">Get Started</Link>
    </section>
  )
}