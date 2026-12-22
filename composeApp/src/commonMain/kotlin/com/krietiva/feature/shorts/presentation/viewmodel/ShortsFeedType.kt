package com.krietiva.feature.shorts.presentation.viewmodel

enum class ShortsFeedType {
    ADMIRING,  // Shorts from people you admire who DON'T admire you back (one-way). Excludes: Lovers, own shorts
    LOVERS,    // Only mutual admirers (both admire each other, is_lovers: true on both records)
    DISCOVER   // Own shorts (sorted by most recent) + creators you are NOT admiring or loving (strangers + people who admire you but you don't admire back)
}
