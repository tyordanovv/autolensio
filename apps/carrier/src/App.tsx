import { useEffect } from "react"
import { AnimatePresence, MotionConfig, motion } from "motion/react"
import { StoreProvider, useStore } from "./store"
import { useHashView } from "./hooks"
import { Sidebar, MobileTabs, MobileTop } from "./components/Shell"
import { Toasts } from "./components/Toasts"
import { RequestDrawer } from "./components/RequestDrawer"
import { Composer } from "./components/Composer"
import { Overview } from "./views/Overview"
import { Requests } from "./views/Requests"
import { Trips } from "./views/Trips"

export default function App() {
  return (
    <StoreProvider>
      <MotionConfig reducedMotion="user">
        <Shell />
      </MotionConfig>
    </StoreProvider>
  )
}

function Shell() {
  const [view, go] = useHashView()
  const { state, dispatch } = useStore()

  // a trip filter (from a toast or a trip card) always lands on the requests board
  useEffect(() => {
    if (state.tripFilter && view !== "requests") go("requests")
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [state.tripFilter])

  useEffect(() => {
    dispatch({ type: "hover", req: null, trip: null })
    if (view !== "requests" && state.tripFilter) dispatch({ type: "tripFilter", id: null })
    window.scrollTo({ top: 0 })
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [view])

  return (
    <>
      <Sidebar view={view} go={go} />
      <MobileTop />
      <main className="lg:pl-[15.5rem]">
        <div className="mx-auto max-w-[86rem] px-4 pb-28 pt-6 sm:px-6 lg:px-10 lg:pb-14 lg:pt-9">
          <AnimatePresence mode="wait" initial={false}>
            <motion.div
              key={view}
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -6 }}
              transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
            >
              {view === "overview" ? <Overview go={go} /> : view === "requests" ? <Requests /> : <Trips go={go} />}
            </motion.div>
          </AnimatePresence>
          <p className="mt-12 border-t pt-4 text-[0.8125rem] text-muted-foreground">
            Демо на таблото за превозвачи в Autolensio. Данните са примерни и не идват от сървъра; заявки и разкрити контакти пристигат на живо, докато демото е отворено.
          </p>
        </div>
      </main>
      <MobileTabs view={view} go={go} />
      <RequestDrawer />
      <Composer onPublished={() => go("trips")} />
      <Toasts />
    </>
  )
}
