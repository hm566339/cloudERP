import { useEffect, useCallback } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';

export const CHAT_RETURN_STORAGE_KEY = 'mark2:last-non-chat-url';

/**
 * Custom hook to manage toggling into and out of Company Chat.
 * When on any non-chat page, automatically records the current path.
 * When the user is on the chat page, clicking the chat icon returns them
 * to the exact page they were on before opening chat.
 *
 * @param {string|number|null} companyId
 */
export function useChatNavigation(companyId) {
  const location = useLocation();
  const navigate = useNavigate();
  const isChatActive = location.pathname.includes('/chat');

  // Continually record last visited non-chat path
  useEffect(() => {
    if (!isChatActive) {
      const fullPath = location.pathname + location.search;
      if (
        fullPath &&
        !fullPath.includes('/login') &&
        !fullPath.includes('/403') &&
        !fullPath.includes('/404')
      ) {
        sessionStorage.setItem(CHAT_RETURN_STORAGE_KEY, fullPath);
      }
    }
  }, [location.pathname, location.search, isChatActive]);

  const getChatPath = useCallback(() => {
    return companyId ? `/company/${companyId}/sales-crm/chat` : '/sales-crm/chat';
  }, [companyId]);

  const toggleChat = useCallback(
    (e) => {
      if (e && e.preventDefault) {
        e.preventDefault();
      }

      if (isChatActive) {
        // Return to the page open before chat
        const returnUrl =
          location.state?.returnUrl || sessionStorage.getItem(CHAT_RETURN_STORAGE_KEY);
        sessionStorage.removeItem(CHAT_RETURN_STORAGE_KEY);

        if (returnUrl && !returnUrl.includes('/chat')) {
          navigate(returnUrl);
        } else if (window.history.length > 1) {
          navigate(-1);
        } else {
          const fallback = companyId ? `/company/${companyId}/dashboard` : '/';
          navigate(fallback);
        }
      } else {
        // Record current path before opening chat
        const currentPath = location.pathname + location.search;
        sessionStorage.setItem(CHAT_RETURN_STORAGE_KEY, currentPath);
        navigate(getChatPath(), { state: { returnUrl: currentPath } });
      }
    },
    [isChatActive, location, navigate, companyId, getChatPath]
  );

  return {
    isChatActive,
    chatPath: getChatPath(),
    toggleChat,
  };
}

export default useChatNavigation;
