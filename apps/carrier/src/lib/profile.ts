import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "./api";
import { useAuth } from "./auth";
import { tripsKey } from "./trips";

/** The parts of GET /api/users/me (UserProfileResponse) this app uses. */
export interface Me {
  userId: string;
  email: string;
  firstName: string | null;
  lastName: string | null;
  phone: string | null;
  accountType: "DEALER" | "CARRIER";
  companyName: string | null;
  companyCity: string | null;
  companyEik: string | null;
  carrierVerified: boolean;
  hasPassword: boolean;
  googleLinked: boolean;
  marketingConsent: boolean;
}

export const meKey = ["me"] as const;

export function useMe() {
  const { userId } = useAuth();
  return useQuery({
    queryKey: meKey,
    queryFn: ({ signal }) => api<Me>("/users/me", { signal }),
    enabled: userId !== null,
    staleTime: 60_000,
  });
}

export interface CompanyInput {
  companyName: string;
  companyCity: string;
  companyEik: string;
  phone: string;
}

/** PUT /api/carrier/profile (CarrierProfileResponse). */
interface CarrierProfile {
  companyName: string;
  companyCity: string;
  companyEik: string | null;
  phone: string;
  carrierVerified: boolean;
  /** The save changed the company's name or EIK, so the verified label was taken off. */
  verificationReset: boolean;
}

export function useUpdateCompany() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (input: CompanyInput) =>
      api<CarrierProfile>("/carrier/profile", {
        method: "PUT",
        body: {
          companyName: input.companyName.trim(),
          companyCity: input.companyCity.trim(),
          companyEik: input.companyEik.trim() || null,
          phone: input.phone.trim(),
        },
      }),
    onSuccess: (profile) => {
      queryClient.setQueryData<Me>(meKey, (me) =>
        me && {
          ...me,
          companyName: profile.companyName,
          companyCity: profile.companyCity,
          companyEik: profile.companyEik,
          phone: profile.phone,
          carrierVerified: profile.carrierVerified,
        },
      );
      // Trips carry the company name and verified label too.
      void queryClient.invalidateQueries({ queryKey: tripsKey });
    },
  });
}

export function useChangePassword() {
  return useMutation({
    mutationFn: (input: { currentPassword: string; newPassword: string }) =>
      // A wrong current password is a 401 INVALID_CURRENT_PASSWORD: a form error, not a dead session.
      api<void>("/auth/change-password", { method: "POST", body: input, allowAuthError: true }),
  });
}

export function useMarketingConsent() {
  const queryClient = useQueryClient();
  return useMutation({
    // Only the marketing list: a missing serviceNotifications leaves that setting as it is.
    mutationFn: (marketingConsent: boolean) =>
      api<{ marketingConsent: boolean }>("/users/me/email-preferences", { method: "PATCH", body: { marketingConsent } }),
    onMutate: async (marketingConsent) => {
      await queryClient.cancelQueries({ queryKey: meKey });
      const previous = queryClient.getQueryData<Me>(meKey);
      queryClient.setQueryData<Me>(meKey, (me) => me && { ...me, marketingConsent });
      return { previous };
    },
    onError: (_error, _value, context) => {
      if (context?.previous) queryClient.setQueryData(meKey, context.previous);
    },
    onSuccess: (prefs) => queryClient.setQueryData<Me>(meKey, (me) => me && { ...me, marketingConsent: prefs.marketingConsent }),
  });
}
