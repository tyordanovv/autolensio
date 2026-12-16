import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { toast } from "sonner";
import { Button, ButtonLink, Spinner } from "@/components/ui";
import { ApiError, errorMessage } from "@/lib/api";
import { DealerAccountError, useAuth } from "@/lib/auth";
import { DEALER_APP_URL } from "@/lib/config";
import { useI18n } from "@/lib/i18n";
import { usePageTitle } from "@/lib/usePageTitle";

type State = "working" | "already" | "invalid" | "missing" | "dealer" | "failed";

/** The link from the confirmation email. Success signs the carrier in and opens their trips. */
export default function VerifyEmail() {
  const { t } = useI18n();
  const { verifyEmail } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const token = params.get("token");
  const [state, setState] = useState<State>(token ? "working" : "missing");
  const [failure, setFailure] = useState("");
  const [attempt, setAttempt] = useState(0);
  usePageTitle(t.verify.working.replace("…", ""));

  useEffect(() => {
    if (!token) return;
    let active = true;
    verifyEmail(token)
      .then(() => {
        if (!active) return;
        toast.success(t.verify.welcome);
        navigate("/trips", { replace: true });
      })
      .catch((error: unknown) => {
        if (!active) return;
        if (error instanceof DealerAccountError) setState("dealer");
        else if (error instanceof ApiError && error.code === "EMAIL_ALREADY_VERIFIED") setState("already");
        else if (error instanceof ApiError && error.code === "INVALID_OR_EXPIRED_TOKEN") setState("invalid");
        else {
          setFailure(errorMessage(error, t));
          setState("failed");
        }
      });
    return () => {
      active = false;
    };
    // `t` changes with the language; the link must not be spent again because of that.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token, attempt, verifyEmail, navigate]);

  if (state === "working") {
    return (
      <div className="flex items-center gap-3 text-[1.0625rem]" role="status">
        <Spinner className="text-primary" />
        {t.verify.working}
      </div>
    );
  }

  const message =
    state === "already" ? t.verify.already
    : state === "invalid" ? t.verify.invalid
    : state === "missing" ? t.verify.missing
    : state === "dealer" ? t.login.dealerAccount
    : failure;

  return (
    <div>
      <p className="text-[1.0625rem]" role={state === "failed" ? "alert" : "status"}>
        {message}
      </p>
      <div className="mt-6 flex flex-col gap-3 sm:flex-row">
        {state === "dealer" ? (
          <a href={`${DEALER_APP_URL}/login`} className="btn btn-primary">
            {t.login.dealerAccountLink} →
          </a>
        ) : state === "failed" ? (
          <Button
            onClick={() => {
              setState("working");
              setAttempt((n) => n + 1);
            }}
          >
            {t.common.retry}
          </Button>
        ) : (
          <ButtonLink to="/login">{t.verify.toLogin}</ButtonLink>
        )}
      </div>
    </div>
  );
}
