import type { Config } from "tailwindcss";

/**
 * Every colour, font, radius and easing is a CSS variable defined once in src/index.css (light and
 * dark); this file only maps them to utilities. See DESIGN.md.
 */
export default {
  // Touch screens get no sticky hover states after a tap.
  future: { hoverOnlyWhenSupported: true },
  content: ["./index.html", "./src/**/*.{ts,tsx}"],
  theme: {
    screens: {
      sm: "480px",
      md: "768px",
      lg: "1024px",
    },
    extend: {
      colors: {
        background: "hsl(var(--background) / <alpha-value>)",
        foreground: "hsl(var(--foreground) / <alpha-value>)",
        card: "hsl(var(--card) / <alpha-value>)",
        primary: {
          DEFAULT: "hsl(var(--primary) / <alpha-value>)",
          foreground: "hsl(var(--primary-foreground) / <alpha-value>)",
          soft: "hsl(var(--primary-soft) / <alpha-value>)",
        },
        band: {
          DEFAULT: "hsl(var(--band) / <alpha-value>)",
          foreground: "hsl(var(--band-foreground) / <alpha-value>)",
          muted: "hsl(var(--band-muted) / <alpha-value>)",
          signal: "hsl(var(--band-signal) / <alpha-value>)",
          danger: "hsl(var(--band-danger) / <alpha-value>)",
        },
        muted: {
          DEFAULT: "hsl(var(--muted) / <alpha-value>)",
          foreground: "hsl(var(--muted-foreground) / <alpha-value>)",
        },
        border: "hsl(var(--border) / <alpha-value>)",
        input: "hsl(var(--input) / <alpha-value>)",
        ring: "hsl(var(--ring) / <alpha-value>)",
        destructive: {
          DEFAULT: "hsl(var(--destructive) / <alpha-value>)",
          foreground: "hsl(var(--destructive-foreground) / <alpha-value>)",
        },
      },
      fontFamily: {
        sans: ["var(--font-sans)"],
        display: ["var(--font-display)"],
      },
      borderRadius: {
        DEFAULT: "var(--radius-control)",
        control: "var(--radius-control)",
        card: "var(--radius-card)",
      },
      transitionTimingFunction: {
        out: "var(--ease-out)",
        sheet: "var(--ease-sheet)",
      },
      transitionDuration: {
        fast: "var(--duration-fast)",
        normal: "var(--duration-normal)",
      },
      maxWidth: {
        app: "64rem",
        form: "36rem",
      },
    },
  },
  plugins: [],
} satisfies Config;
