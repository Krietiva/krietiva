'use client';

import { useQuery } from '@tanstack/react-query';
import { api } from '@/lib/api';

interface PlatformModulesStats {
  challenges: number;
  gigs: number;
  pendingGigSlots: number;
  lockedGroups: number;
  pendingJoinRequests: number;
  creatorWalletsTotalKr: number;
  brandAdWalletsTotalKr: number;
}

export default function ModulesPage() {
  const { data, isLoading, error } = useQuery<PlatformModulesStats>({
    queryKey: ['platform-modules'],
    queryFn: async () => (await api.get('/platform-modules')).data,
    refetchInterval: 30000,
  });

  if (isLoading) return <div className="p-6 text-sm text-gray-400">Loading platform modules...</div>;
  if (error || !data) return <div className="p-6 text-sm text-red-400">Failed to load module metrics.</div>;

  const cards = [
    { label: 'Challenges (Open Competitions)', value: data.challenges },
    { label: 'Gigs (Pay-Per-View)', value: data.gigs },
    { label: 'Pending Gig Slot Audits', value: data.pendingGigSlots },
    { label: 'Paid Locked Groups', value: data.lockedGroups },
    { label: 'Pending Group Join Requests', value: data.pendingJoinRequests },
    { label: 'Creator Wallets Total (Kr)', value: data.creatorWalletsTotalKr.toLocaleString() },
    { label: 'Brand Ad Wallets Total (Kr)', value: data.brandAdWalletsTotalKr.toLocaleString() },
  ];

  return (
    <div className="p-6 space-y-6">
      <div>
        <h1 className="text-2xl font-bold">Challenges, Gigs, Locked Groups & Dual Wallets</h1>
        <p className="text-sm text-gray-400 mt-1">
          Live operational counters across the newly added Krietiva platform modules.
        </p>
      </div>
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {cards.map((c) => (
          <div key={c.label} className="rounded-xl border border-white/10 bg-white/5 p-5">
            <div className="text-xs uppercase tracking-wider text-gray-400">{c.label}</div>
            <div className="text-2xl font-bold mt-2">{c.value}</div>
          </div>
        ))}
      </div>
    </div>
  );
}
