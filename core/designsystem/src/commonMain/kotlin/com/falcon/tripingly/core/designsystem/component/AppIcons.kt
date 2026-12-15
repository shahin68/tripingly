package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.graphics.painter.Painter

/**
 * The app's icon table: the server names an icon by its ID (place kinds, Explore periods in `GET /app-config`), and
 * this is the only place that says what each ID looks like (Shahin, 2026-11-23). An ID keeps its meaning forever and
 * is never reused; an ID the app doesn't know shows the plain Spot icon (1). Kinds are drawn in the icon kit like
 * every other icon (lines, as the pins draw them, Shahin 2026-12-15); a kind drawn like a screen icon is that icon from
 * [TripinlyIcons] (the camera, the heart), so one look is one resource.
 */
private val AppIcons: Map<Int, Painter> = mapOf(
    1 to KindIcons.Other, // other
    2 to TripinlyIcons.Camera, // photo_spot
    3 to TripinlyIcons.Heart, // romantic
    4 to KindIcons.Cafe, // cafe
    5 to KindIcons.Restaurant, // restaurant
    6 to KindIcons.Bar, // bar
    7 to KindIcons.Bakery, // bakery
    8 to KindIcons.FastFood, // fast_food
    9 to KindIcons.Nightlife, // nightlife
    10 to KindIcons.Winery, // winery
    11 to KindIcons.Attraction, // attraction
    12 to KindIcons.Viewpoint, // viewpoint
    13 to KindIcons.Museum, // museum
    14 to KindIcons.Historic, // historic
    15 to KindIcons.Landmark, // landmark
    16 to KindIcons.Zoo, // zoo
    17 to KindIcons.Park, // park
    18 to KindIcons.Nature, // nature
    19 to KindIcons.Beach, // beach
    20 to KindIcons.Entertainment, // entertainment
    21 to KindIcons.Cinema, // cinema
    22 to KindIcons.Sports, // sports
    23 to KindIcons.Spa, // spa
    24 to KindIcons.Kids, // kids
    25 to KindIcons.Library, // library
    26 to KindIcons.Shopping, // shopping
    27 to KindIcons.Market, // market
    28 to KindIcons.Groceries, // groceries
    29 to KindIcons.Stay, // stay
    30 to KindIcons.Camping, // camping
    31 to TripinlyIcons.Train, // transport
    32 to KindIcons.Rental, // rental
    33 to KindIcons.Fuel, // fuel
    34 to KindIcons.Parking, // parking
    35 to KindIcons.Money, // money
    36 to KindIcons.Health, // health
    37 to KindIcons.Pharmacy, // pharmacy
    38 to KindIcons.Toilets, // toilets
    39 to KindIcons.Education, // education
    40 to KindIcons.PublicOffice, // public_office
    60 to KindIcons.ATimePeriod, // a time period
    61 to KindIcons.AllTime, // all time
    62 to KindIcons.Upcoming, // upcoming (Shahin, 2026-12-03)
)

/** Every icon ID the app has, to make one painter per icon (map pins). */
val AppIconIds: Set<Int> get() = AppIcons.keys

/** What icon [id] looks like; the Spot icon for an ID the app doesn't know (yet). */
fun appIcon(id: Int?): Painter = id?.let(AppIcons::get) ?: AppIcons.getValue(SPOT_ICON)

private const val SPOT_ICON = 1
