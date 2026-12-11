import { createRoot } from "react-dom/client"
import App from "./App"
// Self-hosted type, so the demo looks right wherever it is opened (artifact viewer, offline)
import "@fontsource-variable/sofia-sans/index.css"
import "@fontsource-variable/sofia-sans-condensed/index.css"
import "@fontsource/manrope/latin-800.css"
import "./index.css"

createRoot(document.getElementById("root")!).render(<App />)
