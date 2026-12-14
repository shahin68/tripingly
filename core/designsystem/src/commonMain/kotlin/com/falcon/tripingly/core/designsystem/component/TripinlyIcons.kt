package com.falcon.tripingly.core.designsystem.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cottage
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsSubway
import androidx.compose.material.icons.filled.DirectionsTransit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Signpost
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Tram
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterAltOff
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GpsOff
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.HowToVote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LayersClear
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonPinCircle
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.TripOrigin
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The app's one set of icons (Shahin, 2026-12-14): every icon on a screen comes from here, one entry for each look, so
 * the same picture is never two resources. Icons are outlined; a filled one only says that something is on (a flame
 * given, a trip saved) or is a kind of thing, as the ways to travel and the kinds of address are, like the kinds of
 * places in [appIcon], which the server names by ID and the map pins draw. A new icon gets an entry here first.
 */
object TripinlyIcons {
    // Actions and navigation
    val Back: ImageVector get() = Icons.AutoMirrored.Filled.ArrowBack
    val Close: ImageVector get() = Icons.Filled.Close
    val Add: ImageVector get() = Icons.Outlined.Add
    val Check: ImageVector get() = Icons.Filled.Check
    val CheckCircle: ImageVector get() = Icons.Filled.CheckCircle
    val Search: ImageVector get() = Icons.Outlined.Search
    val Settings: ImageVector get() = Icons.Outlined.Settings
    val MoreVert: ImageVector get() = Icons.Filled.MoreVert
    val MoreHoriz: ImageVector get() = Icons.Filled.MoreHoriz
    val ChevronRight: ImageVector get() = Icons.AutoMirrored.Filled.KeyboardArrowRight
    val ChevronDown: ImageVector get() = Icons.Filled.ExpandMore
    val ChevronUp: ImageVector get() = Icons.Filled.ExpandLess
    val ArrowUp: ImageVector get() = Icons.Filled.ArrowUpward
    val Swap: ImageVector get() = Icons.Filled.SwapVert
    val OpenInNew: ImageVector get() = Icons.AutoMirrored.Outlined.OpenInNew
    val Leave: ImageVector get() = Icons.AutoMirrored.Outlined.Logout
    val Refresh: ImageVector get() = Icons.Outlined.Refresh
    val Filter: ImageVector get() = Icons.Filled.FilterList
    val FilterOff: ImageVector get() = Icons.Outlined.FilterAltOff
    val Edit: ImageVector get() = Icons.Outlined.Edit
    val Delete: ImageVector get() = Icons.Outlined.Delete
    val ClearAll: ImageVector get() = Icons.Outlined.DeleteSweep
    val Remove: ImageVector get() = Icons.Outlined.RemoveCircleOutline
    val Share: ImageVector get() = Icons.Outlined.Share
    val Link: ImageVector get() = Icons.Filled.Link
    val Send: ImageVector get() = Icons.AutoMirrored.Filled.Send
    val Grid: ImageVector get() = Icons.Outlined.GridView

    // Status and safety
    val Info: ImageVector get() = Icons.Outlined.Info
    val Error: ImageVector get() = Icons.Filled.ErrorOutline
    val Flag: ImageVector get() = Icons.Outlined.Flag
    val Block: ImageVector get() = Icons.Outlined.Block
    val Hidden: ImageVector get() = Icons.Outlined.VisibilityOff
    val Lock: ImageVector get() = Icons.Outlined.Lock
    val Public: ImageVector get() = Icons.Outlined.Public
    val Email: ImageVector get() = Icons.Outlined.Email
    val Username: ImageVector get() = Icons.Outlined.AlternateEmail
    val Birthday: ImageVector get() = Icons.Outlined.Cake
    val Notifications: ImageVector get() = Icons.Outlined.Notifications
    val Sparkle: ImageVector get() = Icons.Outlined.AutoAwesome
    val Bolt: ImageVector get() = Icons.Rounded.Bolt
    val Verified: ImageVector get() = Icons.Outlined.Verified
    val Star: ImageVector get() = Icons.Outlined.StarOutline
    val Vote: ImageVector get() = Icons.Outlined.HowToVote
    val CleanUp: ImageVector get() = Icons.Outlined.CleaningServices

    // On and off: the filled one shows it is on
    val Flame: ImageVector get() = Icons.Outlined.LocalFireDepartment
    val FlameOn: ImageVector get() = Icons.Filled.LocalFireDepartment
    val Heart: ImageVector get() = Icons.Outlined.FavoriteBorder
    val HeartOn: ImageVector get() = Icons.Filled.Favorite
    val Bookmark: ImageVector get() = Icons.Outlined.BookmarkBorder
    val BookmarkOn: ImageVector get() = Icons.Outlined.Bookmark
    val BookmarkRemove: ImageVector get() = Icons.Outlined.BookmarkRemove
    val NearMe: ImageVector get() = Icons.Outlined.NearMe
    val NearMeOn: ImageVector get() = Icons.Filled.NearMe
    val Layers: ImageVector get() = Icons.Outlined.Layers
    val LayersOff: ImageVector get() = Icons.Outlined.LayersClear

    // People
    val Person: ImageVector get() = Icons.Outlined.Person
    val PersonAdd: ImageVector get() = Icons.Outlined.PersonAdd
    val PersonRemove: ImageVector get() = Icons.Outlined.PersonRemove
    val PersonCheck: ImageVector get() = Icons.Outlined.HowToReg
    val Group: ImageVector get() = Icons.Outlined.Group
    val Community: ImageVector get() = Icons.Outlined.Groups
    val PersonPin: ImageVector get() = Icons.Outlined.PersonPinCircle
    val Comment: ImageVector get() = Icons.AutoMirrored.Outlined.Comment

    // Trips, maps and routes
    val Trip: ImageVector get() = Icons.Outlined.Luggage
    val Explore: ImageVector get() = Icons.Outlined.Explore
    val TravelExplore: ImageVector get() = Icons.Outlined.TravelExplore
    val Map: ImageVector get() = Icons.Outlined.Map
    val Place: ImageVector get() = Icons.Outlined.Place
    val PinDrop: ImageVector get() = Icons.Outlined.PinDrop
    val MyLocation: ImageVector get() = Icons.Filled.MyLocation
    val FitView: ImageVector get() = Icons.Outlined.CenterFocusStrong
    val GpsOff: ImageVector get() = Icons.Outlined.GpsOff
    val LocationOff: ImageVector get() = Icons.Outlined.LocationOff
    val Directions: ImageVector get() = Icons.Outlined.Directions
    val RouteStart: ImageVector get() = Icons.Outlined.TripOrigin
    val Website: ImageVector get() = Icons.Outlined.Language
    val Calendar: ImageVector get() = Icons.Outlined.CalendarMonth
    val EditDates: ImageVector get() = Icons.Outlined.EditCalendar
    val Schedule: ImageVector get() = Icons.Outlined.Schedule

    // Photos
    val Camera: ImageVector get() = Icons.Outlined.PhotoCamera
    val AddAPhoto: ImageVector get() = Icons.Outlined.AddAPhoto
    val AddPhoto: ImageVector get() = Icons.Outlined.AddPhotoAlternate
    val Photos: ImageVector get() = Icons.Outlined.PhotoLibrary

    // Ways to travel: filled, like the kinds of places on the pins
    val Walk: ImageVector get() = Icons.AutoMirrored.Filled.DirectionsWalk
    val Bike: ImageVector get() = Icons.AutoMirrored.Filled.DirectionsBike
    val Car: ImageVector get() = Icons.Filled.DirectionsCar
    val Tram: ImageVector get() = Icons.Filled.Tram
    val Train: ImageVector get() = Icons.Filled.Train
    val Subway: ImageVector get() = Icons.Filled.DirectionsSubway
    val Bus: ImageVector get() = Icons.Filled.DirectionsBus
    val Boat: ImageVector get() = Icons.Filled.DirectionsBoat
    val Transit: ImageVector get() = Icons.Filled.DirectionsTransit

    // Kinds of address in search: filled, like the kinds of places
    val House: ImageVector get() = Icons.Filled.Home
    val Street: ImageVector get() = Icons.Filled.Signpost
    val Village: ImageVector get() = Icons.Filled.Cottage
    val District: ImageVector get() = Icons.Filled.Apartment
    val City: ImageVector get() = Icons.Filled.LocationCity
}
