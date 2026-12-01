package com.clearchain.app.presentation.admin.dashboard

sealed class AdminDashboardEvent {
    object RefreshStats : AdminDashboardEvent()
    object LoadMoreAlerts : AdminDashboardEvent()

    /** The dashboard came back into view: reload quietly, unless a load is already running. */
    object ReloadOnReturn : AdminDashboardEvent()
}
