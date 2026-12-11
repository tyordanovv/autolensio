import type { Config } from "tailwindcss"
import containerQueries from "@tailwindcss/container-queries"

const c = (v: string) => `hsl(var(--${v}) / <alpha-value>)`

export default {
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        background: c("background"),
        foreground: c("foreground"),
        card: c("card"),
        primary: { DEFAULT: c("primary"), foreground: c("primary-foreground") },
        ink: { DEFAULT: c("ink"), foreground: c("ink-foreground"), raised: c("ink-raised") },
        muted: { DEFAULT: c("muted"), foreground: c("muted-foreground") },
        border: c("border"),
        signal: { DEFAULT: c("signal"), soft: c("signal-soft") },
        ok: c("ok"),
      },
      fontFamily: {
        sans: ["var(--font-sans)"],
        display: ["var(--font-display)"],
        wordmark: ["Manrope", "var(--font-sans)"],
      },
      transitionTimingFunction: { instrument: "var(--ease-out)" },
      borderRadius: { lg: "0.75rem", md: "0.5rem", sm: "0.375rem" },
    },
  },
  plugins: [containerQueries],
} satisfies Config
