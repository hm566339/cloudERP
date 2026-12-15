/**
 * Maps legacy `unload` listeners (e.g. from sockjs-client) to `pagehide`
 * so Permissions-Policy `unload=()` headers do not trigger browser violations.
 */
export function installUnloadPolicyShim(target = typeof window !== 'undefined' ? window : null) {
  if (!target || typeof target.addEventListener !== 'function' || target.__unloadPolicyShimInstalled) {
    return false;
  }

  const origAdd = target.addEventListener.bind(target);
  const origRemove = target.removeEventListener.bind(target);

  target.addEventListener = function patchedAddEventListener(type, listener, options) {
    const mappedType = type === 'unload' ? 'pagehide' : type;
    return origAdd(mappedType, listener, options);
  };

  target.removeEventListener = function patchedRemoveEventListener(type, listener, options) {
    const mappedType = type === 'unload' ? 'pagehide' : type;
    return origRemove(mappedType, listener, options);
  };

  target.__unloadPolicyShimInstalled = true;
  return true;
}

installUnloadPolicyShim();
