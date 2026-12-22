// A page that needs login sends the person to /entrar with { from } in the router state, and the
// sign in and sign up pages go back to it. It is not in the URL, so a link cannot forge it.
export function returnPath(state: unknown): string | undefined {
  if (typeof state === 'object' && state !== null && 'from' in state && typeof state.from === 'string') {
    return state.from
  }
}
