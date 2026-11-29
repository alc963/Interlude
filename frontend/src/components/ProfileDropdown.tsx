import { useEffect, useRef, useState, type KeyboardEvent as ReactKeyboardEvent } from 'react'
import { Link } from 'react-router'

interface ProfileDropdownProps {
  displayName?: string
  onLogout: () => void
}

export default function ProfileDropdown({ displayName = 'User', onLogout }: ProfileDropdownProps) {
  const [isOpen, setIsOpen] = useState(false)
  const dropdownRef = useRef<HTMLDivElement>(null)
  const buttonRef = useRef<HTMLButtonElement>(null)
  const menuRef = useRef<HTMLDivElement>(null)
  const initial = displayName.trim().charAt(0).toUpperCase() || 'U'

  useEffect(() => {
    if (!isOpen) return

    const handlePointerDown = (event: PointerEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setIsOpen(false)
      }
    }

    const handleKeyDown = (event: globalThis.KeyboardEvent) => {
      if (event.key === 'Escape') {
        setIsOpen(false)
        buttonRef.current?.focus()
      }
    }

    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)

    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [isOpen])

  useEffect(() => {
    if (isOpen) {
      menuRef.current?.querySelector<HTMLElement>('[role="menuitem"]')?.focus()
    }
  }, [isOpen])

  function handleMenuKeyDown(event: ReactKeyboardEvent<HTMLDivElement>) {
    const items = menuRef.current?.querySelectorAll<HTMLElement>('[role="menuitem"]')
    if (!items?.length) return

    const currentIndex = Array.from(items).indexOf(document.activeElement as HTMLElement)
    let nextIndex: number | null = null

    if (event.key === 'ArrowDown') nextIndex = (currentIndex + 1) % items.length
    if (event.key === 'ArrowUp') nextIndex = (currentIndex - 1 + items.length) % items.length
    if (event.key === 'Home') nextIndex = 0
    if (event.key === 'End') nextIndex = items.length - 1

    if (nextIndex !== null) {
      event.preventDefault()
      items[nextIndex].focus()
    }
  }

  function closeMenu() {
    setIsOpen(false)
  }

  return (
    <div ref={dropdownRef} className="relative">
      <button
        ref={buttonRef}
        type="button"
        aria-label={`${displayName} profile menu`}
        aria-haspopup="menu"
        aria-expanded={isOpen}
        aria-controls="profile-menu"
        onClick={() => setIsOpen((open) => !open)}
        className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-full bg-accent text-sm font-bold text-on-accent focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent"
      >
        {initial}
      </button>

      {isOpen && (
        <div
          ref={menuRef}
          id="profile-menu"
          role="menu"
          aria-label="Profile"
          onKeyDown={handleMenuKeyDown}
          className="absolute right-0 top-full z-50 mt-2 w-52 rounded-lg border border-line bg-surface p-1.5 shadow-xl"
        >
          {/* TODO: Add the /profile route when the profile page is implemented. */}
          <Link
            to="/profile"
            role="menuitem"
            onClick={closeMenu}
            className="block rounded-md px-3 py-2 text-sm text-text hover:bg-line focus:bg-line focus:outline-none"
          >
            Profile
          </Link>
          {/* TODO: Add the /history route when the listening history page is implemented. */}
          <Link
            to="/history"
            role="menuitem"
            onClick={closeMenu}
            className="block rounded-md px-3 py-2 text-sm text-text hover:bg-line focus:bg-line focus:outline-none"
          >
            Listening History
          </Link>
          <Link
            to="/settings"
            role="menuitem"
            onClick={closeMenu}
            className="block rounded-md px-3 py-2 text-sm text-text hover:bg-line focus:bg-line focus:outline-none"
          >
            Settings
          </Link>

          <div role="separator" className="my-1 border-t border-line" />

          <button
            type="button"
            role="menuitem"
            onClick={() => {
              closeMenu()
              void onLogout()
            }}
            className="block w-full cursor-pointer rounded-md px-3 py-2 text-left text-sm text-text hover:bg-line focus:bg-line focus:outline-none"
          >
            Log out
          </button>
        </div>
      )}
    </div>
  )
}
