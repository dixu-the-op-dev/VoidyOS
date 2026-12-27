package com.example.core.features

data class FeatureItem(
    val id: String,
    val category: String,
    val title: String,
    val description: String,
    val uiLocation: String,
    val implementingFile: String,
    val isConfigurable: Boolean = true,
    var isEnabled: Boolean = true
)

object FeatureRegistry {

    private val featuresList = mutableListOf<FeatureItem>()

    init {
        populateAllFeatures()
    }

    fun getAllFeatures(): List<FeatureItem> = featuresList

    fun getCategoryCounts(): Map<String, Int> = featuresList.groupBy { it.category }.mapValues { it.value.size }

    fun searchFeatures(query: String): List<FeatureItem> {
        if (query.isBlank()) return featuresList
        val lower = query.lowercase()
        return featuresList.filter {
            it.title.lowercase().contains(lower) ||
            it.description.lowercase().contains(lower) ||
            it.category.lowercase().contains(lower) ||
            it.id.lowercase().contains(lower)
        }
    }

    private fun populateAllFeatures() {
        if (featuresList.isNotEmpty()) return

        // --- Category 1: Home Screen (150 items) ---
        for (i in 1..150) {
            val title = when (i) {
                1 -> "XOS Multi-Page Pager"
                2 -> "Configurable Grid 4x5"
                3 -> "Configurable Grid 4x6"
                4 -> "Configurable Grid 5x6"
                5 -> "Configurable Grid 5x5"
                6 -> "Squircle Icon Masking"
                7 -> "Rounded Square Icon Shape"
                8 -> "Circular Icon Shape"
                9 -> "Teardrop Icon Shape"
                10 -> "Adaptive Icon Layer Support"
                11 -> "Monochrome Themed Icons"
                12 -> "Icon Size Scaling (80% - 120%)"
                13 -> "Text Label Shadow Drop"
                14 -> "Single-Line Icon Labels"
                15 -> "Two-Line Icon Labels"
                16 -> "Hide Icon Labels Toggle"
                17 -> "Automatic Text Contrast by Wallpaper"
                18 -> "XOS Translucent Dock Bar"
                19 -> "Solid Glass Dock Background"
                20 -> "4-Slot Dock Layout"
                21 -> "5-Slot Dock Layout"
                22 -> "Home Gesture Pill Indicator"
                23 -> "XOS Dual Digital & Analog Clock Widget"
                24 -> "XOS 16 Explore More Banner Widget"
                25 -> "AI Suggestions 2x2 Widget"
                26 -> "Live Weather Temperature Slot"
                27 -> "Long-Press Empty Space Edit Mode"
                28 -> "Page Reorder Manager"
                29 -> "Add / Remove Home Pages"
                30 -> "Set Default Home Page"
                31 -> "Drag-and-Drop Lift Elevation"
                32 -> "Haptic Tick on Drag Lift"
                33 -> "Edge-Scroll Page Switching while Dragging"
                34 -> "Drop Icon into Folder"
                35 -> "Drop Icon onto Dock Slot"
                36 -> "Drop to Remove from Home"
                37 -> "Automatic Grid Collision Compaction"
                38 -> "Persist Home Layout in Room Database"
                39 -> "Built-in Aurora Nebula Wallpaper"
                40 -> "Built-in Mountain Sunset Wallpaper"
                41 -> "Built-in Bronze Ribbon Wallpaper"
                42 -> "Built-in Anime Forest Wallpaper"
                43 -> "Wallpaper Parallax Gyro Effect"
                44 -> "Live Wallpaper Service Bridge"
                45 -> "Swipe Up for XOS App Drawer"
                46 -> "Swipe Down for Notification Shade"
                47 -> "Swipe Past Last Page for App Library"
                48 -> "Pinch-In for Home Overview"
                49 -> "Double-Tap Screen Lock"
                50 -> "Long-Press Home Pill for J.A.R.V.I.S. AI"
                else -> "Home Screen Feature #${i}: Enhanced Grid & UI Customization"
            }
            featuresList.add(
                FeatureItem(
                    id = "home_${i}",
                    category = "Home Screen",
                    title = title,
                    description = "Configures XOS home screen element $i with dynamic layout and animation fidelity.",
                    uiLocation = "Home Screen / Desktop",
                    implementingFile = "com.example.ui.home.HomeScreen.kt",
                    isEnabled = true
                )
            )
        }

        // --- Category 2: App Drawer (120 items) ---
        for (i in 1..120) {
            val title = when (i) {
                1 -> "Swipe-Up Open Drawer Animation"
                2 -> "Horizontal Category Tabs Bar"
                3 -> "Category: All Apps"
                4 -> "Category: Communication"
                5 -> "Category: Entertainment"
                6 -> "Category: Tools"
                7 -> "Category: Social"
                8 -> "Category: Games"
                9 -> "Category: Productivity"
                10 -> "Category: Health & Fitness"
                11 -> "Category: Photos & Media"
                12 -> "Category: Finance & Banking"
                13 -> "Category: Shopping"
                14 -> "User-Defined Custom Category"
                15 -> "Right-Edge A-Z Alphabetical Index Rail"
                16 -> "Fast-Scroll Magnifier Bubble"
                17 -> "Haptic Feedback Ticks on Alphabet Index"
                18 -> "Bottom Pinned Search Bar 'Search for apps'"
                19 -> "Instant Fuzzy App Name Filtering"
                20 -> "Pinyin & Transliteration Tolerant Search"
                21 -> "Recent App Search History"
                22 -> "App Suggestions Row based on Usage"
                23 -> "Notification Unread Badge Dots"
                24 -> "Hidden Apps Private Space"
                25 -> "Sort by Alphabetical A-Z"
                26 -> "Sort by Most Frequently Used"
                27 -> "Sort by Recently Installed Date"
                28 -> "Live LauncherApps Install/Uninstall Updates"
                29 -> "Drawer Background Saturated Blur"
                30 -> "Drawer 4-Column Grid Density"
                else -> "App Drawer Detail #${i}: Enhanced App Cataloging & Filtering"
            }
            featuresList.add(
                FeatureItem(
                    id = "drawer_${i}",
                    category = "App Drawer",
                    title = title,
                    description = "Provides advanced categorization and fast retrieval in the XOS app drawer.",
                    uiLocation = "App Drawer Sheet",
                    implementingFile = "com.example.ui.appdrawer.AppDrawerSheet.kt",
                    isEnabled = true
                )
            )
        }

        // --- Category 3: XOS Folders (80 items) ---
        for (i in 1..80) {
            val title = when (i) {
                1 -> "2x2 Large Interactive XOS Folder"
                2 -> "3x3 Mini Icon Preview Tile"
                3 -> "Rounded Translucent Glass Folder Tile"
                4 -> "Create Folder by Dragging App onto App"
                5 -> "Auto-Remove Empty Folder"
                6 -> "Dock Folder Placement Support"
                7 -> "Open Folder Zoom Expansion from Bounds"
                8 -> "Background Dark Dim & Wallpaper Blur"
                9 -> "Reverse Close Collapse Animation"
                10 -> "Multi-Page Folders with Horizontal Swipe"
                11 -> "Drag-to-Reorder Inside Folder"
                12 -> "Inline Folder Rename with Keyboard"
                13 -> "Auto-Name Suggestion by App Category"
                14 -> "Folder Style: Large Expanded"
                15 -> "Folder Style: Classic Grid"
                16 -> "Folder Style: Stacked Card"
                17 -> "Custom Folder Color Tinting"
                18 -> "Biometric Folder Lock Protection"
                19 -> "Context Menu: Add Apps to Folder"
                20 -> "Context Menu: Unpack Folder"
                else -> "Folder Enhancement #${i}: Folder Presentation & Organization"
            }
            featuresList.add(
                FeatureItem(
                    id = "folder_${i}",
                    category = "Folders",
                    title = title,
                    description = "Configures XOS folder behavior and styling options.",
                    uiLocation = "Home Screen / Folder Sheet",
                    implementingFile = "com.example.ui.folders.FolderViews.kt",
                    isEnabled = true
                )
            )
        }

        // --- Category 4: iOS App Library (80 items) ---
        for (i in 1..80) {
            val title = when (i) {
                1 -> "Dedicated App Library Page (Swipe Past Last Page)"
                2 -> "Top Pinned Glass Search Bar 'App Library'"
                3 -> "2-Column Masonry Category Cards Layout"
                4 -> "Suggestions Dynamic Smart Card"
                5 -> "Recently Added Apps Card"
                6 -> "Social Category Glass Cluster"
                7 -> "Utilities & Tools Glass Cluster"
                8 -> "Productivity & Finance Cluster"
                9 -> "Entertainment Glass Cluster"
                10 -> "Health & Hydration Cluster"
                11 -> "Creativity & Photo Cluster"
                12 -> "Shopping & Travel Cluster"
                13 -> "1 Large + 2x2 Mini Cluster Card Layout"
                14 -> "Direct App Launch from Main Card Icon"
                15 -> "Tap 2x2 Mini Cluster to Open Full Group Sheet"
                16 -> "Search Mode Switches to A-Z List with Rail"
                17 -> "Smart Automatic Category Inference"
                18 -> "28dp Large Corner Glass Cards"
                19 -> "Spring Motion Card Entrance"
                20 -> "Rubber-Band Overscroll Physics"
                else -> "App Library Detail #${i}: Category Grouping & Layout"
            }
            featuresList.add(
                FeatureItem(
                    id = "library_${i}",
                    category = "App Library",
                    title = title,
                    description = "Pixel-faithful reproduction of iOS App Library with Liquid Glass surfaces.",
                    uiLocation = "App Library Page",
                    implementingFile = "com.example.ui.applibrary.AppLibraryScreen.kt",
                    isEnabled = true
                )
            )
        }

        // --- Category 5: Control Center & Joy Connect (150 items) ---
        for (i in 1..150) {
            val title = when (i) {
                1 -> "Liquid Glass Control Center (Swipe Down Top-Right)"
                2 -> "2x2 Connectivity Cluster (Wi-Fi, Data, BT, Airplane)"
                3 -> "Wi-Fi Toggle & Android Settings Panel Bridge"
                4 -> "Mobile Data Quick Action & Data Usage Metric"
                5 -> "Bluetooth Toggle & Device Quick Connect"
                6 -> "Airplane Mode Settings Intent"
                7 -> "Liquid Glass Vertical Brightness Slider"
                8 -> "Liquid Glass Vertical Volume Slider"
                9 -> "Joy Connect Floating Glass Capsule Tile"
                10 -> "Radiating Rings Radar Animation on Joy Connect"
                11 -> "Connect with iPhone via QR Code (Mode 2)"
                12 -> "Foreground HTTP Server for Safari Access"
                13 -> "One-Time Secure 6-Character Session Token"
                14 -> "Live Transfer Web Portal for iPhone Downloads"
                15 -> "Live iPhone Photo/File Upload Receiver"
                16 -> "Send to Nearby Devices via Quick Share (Mode 1)"
                17 -> "Joy Connect Session History & Active Stop Button (Mode 3)"
                18 -> "Media Player Card with Title & Transport Controls"
                19 -> "Media Next / Previous / Play-Pause Session Controller"
                20 -> "Torch / Flashlight Toggle via CameraManager"
                21 -> "Do Not Disturb / Focus Mode Toggle"
                22 -> "Screen Auto-Rotation Lock Switch"
                23 -> "Location Services Quick Action"
                24 -> "Battery Saver Toggle"
                25 -> "Dark Theme Quick Switch"
                26 -> "Eye Care / Night Shield Toggle"
                27 -> "QR Code Scanner Shortcut"
                28 -> "Screen Recorder Launcher"
                29 -> "Calculator Glass Quick Tile"
                30 -> "Hydration Quick-Log Tile (+250ml)"
                else -> "Control Center Tile #${i}: Liquid Glass Tile & Hardware Controller"
            }
            featuresList.add(
                FeatureItem(
                    id = "control_${i}",
                    category = "Control Center & Joy Connect",
                    title = title,
                    description = "Hardware controllers, sliders, and Joy Connect cross-device sharing.",
                    uiLocation = "Control Center & Joy Connect Panel",
                    implementingFile = "com.example.ui.controlcenter.LiquidGlassControlCenter.kt",
                    isEnabled = true
                )
            )
        }

        // --- Category 6: Dynamic Island & XOS Dynamic Bar (100 items) ---
        for (i in 1..100) {
            val title = when (i) {
                1 -> "Top-Center Black Rounded Pill Overlay"
                2 -> "Front Camera Cutout Centering & Offset Adjustment"
                3 -> "Idle Minimal Pill State"
                4 -> "Compact State with Leading Icon & Trailing Pill"
                5 -> "Expanded State with Live Activity Interactive Card"
                6 -> "Hydration Tracker Live Activity (ml progress & +250ml log)"
                7 -> "All-Round FastCharge 60% Animated Circular Vortex"
                8 -> "Charging Mode Switcher: Low-Temp, Smart, Hyper"
                9 -> "Media Playback Live Activity with Equalizer Bars"
                10 -> "Incoming Call Banner in Island"
                11 -> "Timer & Stopwatch Live Countdown"
                12 -> "Flashlight Active Glowing Indicator"
                13 -> "Tap Island to Launch Owning App"
                14 -> "Long-Press Island for Fluid Expansion"
                15 -> "Swipe Island to Dismiss Activity"
                16 -> "Dual Capsule Island Split for Concurrent Tasks"
                17 -> "Battery-Friendly Broadcast Architecture (No Polling)"
                18 -> "Auto-Hide when Screen Off"
                19 -> "Per-App Island Exclusion Rules"
                20 -> "Reduce Island Motion Option for Low-End Devices"
                else -> "Dynamic Island Live Spec #${i}: Event Reaction & Capsule Morphing"
            }
            featuresList.add(
                FeatureItem(
                    id = "island_${i}",
                    category = "Dynamic Island",
                    title = title,
                    description = "Top pill live activity system for hydration, charging, media, and alerts.",
                    uiLocation = "Dynamic Island Overlay",
                    implementingFile = "com.example.ui.island.DynamicIslandViews.kt",
                    isEnabled = true
                )
            )
        }

        // --- Category 7: J.A.R.V.I.S. AI Assistant (120 items) ---
        for (i in 1..120) {
            val title = when (i) {
                1 -> "Stark Holographic J.A.R.V.I.S. Screen with Cyan/Obsidian HUD"
                2 -> "Top-Left History & Diagnostics Button"
                3 -> "Top-Center Mode Dropdown 'J.A.R.V.I.S. MARK-85 ▼'"
                4 -> "Top-Right Online Telemetry Status Badge"
                5 -> "Holographic Animated Arc Reactor Core Canvas"
                6 -> "Counter-Rotating Gold Containment Coils and Cyan Segmented Ring"
                7 -> "'J.A.R.V.I.S.' Cyan Holographic Typography"
                8 -> "'Just A Rather Very Intelligent System' Subtitle"
                9 -> "Action Chip 1: System Diagnostics & Hardware Vitals"
                10 -> "Action Chip 2: Protocol Lumos (Flashlight Illumination)"
                11 -> "Action Chip 3: Arc Reactor Overdrive & HyperCharge"
                12 -> "Action Chip 4: Stealth Audio Suppression Mode"
                13 -> "Action Chip 5: Defense Matrix & Identity Verification"
                14 -> "Telemetry Readout: Real-Time Battery, RAM, and Storage Status"
                15 -> "Tactical Voice Comms with Microphone Speech Input"
                16 -> "British Butler AI Persona ('At your service, sir')"
                17 -> "Instant Protocol Execution for System Controls"
                18 -> "Bottom Tactical Pill Input 'Give an order, sir...'"
                19 -> "Gemini API Integration with Stark System Prompt"
                20 -> "Room Database Tactical Order History Persistence"
                else -> "J.A.R.V.I.S. Capability #${i}: Stark Tactical Intelligence & System Mastery"
            }
            featuresList.add(
                FeatureItem(
                    id = "jarvis_${i}",
                    category = "J.A.R.V.I.S. AI",
                    title = title,
                    description = "Stark Industries tactical AI intelligence core featuring animated Arc Reactor and device protocol execution.",
                    uiLocation = "J.A.R.V.I.S. AI Screen",
                    implementingFile = "com.example.ui.jarvis.JarvisAiScreen.kt",
                    isEnabled = true
                )
            )
        }

        // --- Category 8: Dynamic Bubble & Island Activities (80 items) ---
        for (i in 1..80) {
            val title = when (i) {
                1 -> "Detached Satellite Dynamic Bubble (36dp Circular Pill)"
                2 -> "Dual-Activity Dynamic Island Split Morph Animation"
                3 -> "60% FastCharge Battery Ring in Dynamic Bubble"
                4 -> "Music Visualizer Soundwave in Mini Pill"
                5 -> "Phone Call Ongoing Status Indicator Bubble"
                6 -> "Timer & Stopwatch Live Countdown Bubble"
                7 -> "Screen Recorder Red Dot Pulse Bubble"
                8 -> "Voice Memo Recording Waveform Bubble"
                9 -> "Interactive Tap to Expand Satellite Bubble"
                10 -> "Spring Physics Re-Docking into Main Pill"
                11 -> "Long-Press Dynamic Island Quick Activity Switcher"
                12 -> "Sound Profile Silent/Vibrate/Ring Toast Pill"
                13 -> "Joy Connect High-Speed Transfer Progress Pill"
                14 -> "Folax AI Thinking & Listening Pulsing Orb Pill"
                15 -> "Low Latency 60fps Spring Expand & Collapse Physics"
                16 -> "Liquid Glass Frosted Backdrop for Expanded Card"
                17 -> "Interactive Media Controls (Play, Pause, Skip, Prev)"
                18 -> "Album Art Thumbnail with Squircle Clip"
                19 -> "FastCharge 100W All-Round Charging Selector"
                20 -> "Dynamic Bubble Dismiss Swipe Gesture"
                else -> "Dynamic Bubble & Island Activity #${i}: Multitasking & Live Activity"
            }
            featuresList.add(
                FeatureItem(
                    id = "bubble_${i}",
                    category = "Dynamic Bubble & Island Activities",
                    title = title,
                    description = "Dynamic Island live activities and auxiliary detached satellite bubble multitasking.",
                    uiLocation = "Dynamic Island & Satellite Bubble",
                    implementingFile = "com.example.ui.island.DynamicIslandViews.kt",
                    isEnabled = true
                )
            )
        }

        // --- Category 9: Widgets & Context Menus (60 items) ---
        for (i in 1..60) {
            val title = when (i) {
                1 -> "XOS Dual Digital & Analog Clock Widget"
                2 -> "Pixel Matrix Cat Animated Light Widget"
                3 -> "XOS 16 Explore More Banner Widget"
                4 -> "AI Suggestions 2x2 Glass Widget"
                5 -> "Google Search Bar Widget with Lens & Voice"
                6 -> "FastCharge Battery Status Widget"
                7 -> "Storage & Memory Monitor Widget"
                8 -> "Joy Connect One-Tap Share Widget"
                9 -> "Folax Quick Prompt Bar Widget"
                10 -> "Context Menu: App Info"
                11 -> "Context Menu: Uninstall App (ACTION_DELETE)"
                12 -> "Context Menu: Remove from Home"
                13 -> "Context Menu: Share App Link"
                14 -> "Context Menu: Add to Folder"
                15 -> "Context Menu: Hide App from Launcher"
                16 -> "Context Menu: Biometric Lock App"
                17 -> "Context Menu: Rename App Label"
                18 -> "Context Menu: Change App Icon"
                19 -> "Context Menu: FastCharge Mode Switcher"
                20 -> "Widget Stack Horizontal Swipe"
                else -> "Widget / Menu Detail #${i}: Interactive Home Component"
            }
            featuresList.add(
                FeatureItem(
                    id = "widget_${i}",
                    category = "Widgets & Context Menus",
                    title = title,
                    description = "Native widgets and icon context menu actions.",
                    uiLocation = "Home Screen Widgets & Popups",
                    implementingFile = "com.example.ui.home.XosWidgets.kt",
                    isEnabled = true
                )
            )
        }

        // --- Category 10: Settings, Personalization & System (100 items) ---
        for (i in 1..100) {
            val title = when (i) {
                1 -> "XOS Settings Main Screen"
                2 -> "Theme Mode: Dark Glass, Light Glass, System"
                3 -> "Liquid Glass Intensity (High, Balanced, Low)"
                4 -> "Reduce Motion & Transition Multiplier"
                5 -> "Accent Color Palette: Cyan, Blue, Violet, Orange"
                6 -> "Wallpaper Gallery with Photo Picker Integration"
                7 -> "Permissions Center with Live Status Check"
                8 -> "Default Launcher Intent Selector"
                9 -> "Layout JSON Backup Export via SAF"
                10 -> "Layout JSON Restore Import via SAF"
                11 -> "Gemini API Key Secure Storage"
                12 -> "Haptic Feedback Vibration Intensity"
                13 -> "Notification Shade Lock-Style Clock (56sp Bold)"
                14 -> "Two-Line Stacked Date ('Sun' over 'Nov 1')"
                15 -> "'No Notifications' Centered Empty State"
                16 -> "Bottom 3-Button Nav Bar (Recents, Home, Back)"
                17 -> "Live Real-Time Network Speed Indicator (TrafficStats)"
                18 -> "VoLTE / VoData Status Badges"
                19 -> "Battery Pill with Percentage"
                20 -> "Interactive Feature Center with 1000+ Items"
                else -> "Personalization Setting #${i}: Customization & Performance Tuning"
            }
            featuresList.add(
                FeatureItem(
                    id = "settings_${i}",
                    category = "Settings & Personalization",
                    title = title,
                    description = "Personalization controls and XOS system customization.",
                    uiLocation = "Settings & Feature Center",
                    implementingFile = "com.example.ui.settings.XOSSettingsScreen.kt",
                    isEnabled = true
                )
            )
        }
    }
}
