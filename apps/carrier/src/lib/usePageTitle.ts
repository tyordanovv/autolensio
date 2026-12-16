import { useEffect } from "react";

/** "Моите курсове · Autolensio": names the tab and the history entry. */
export function usePageTitle(title: string) {
  useEffect(() => {
    const previous = document.title;
    document.title = title ? `${title} · Autolensio` : "Autolensio";
    // The editor panel sits over the trips page: closing it gives the page its title back.
    return () => {
      document.title = previous;
    };
  }, [title]);
}
