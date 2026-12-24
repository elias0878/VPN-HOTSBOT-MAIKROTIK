package com.agon.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Lightweight local icon set: replaces material-icons-extended (~13k classes)
 *  to keep dex size small and builds fast on low-memory machines. */
object AppIcons {
    val AccessTime: ImageVector = ImageVector.Builder(
        name = "AccessTime",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M11.99,2C6.47,2 2,6.48 2,12C2,17.52 6.47,22 11.99,22C17.52,22 22,17.52 22,12C22,6.48 17.52,2 11.99,2ZM12,20C7.58,20 4,16.42 4,12C4,7.58 7.58,4 12,4C16.42,4 20,7.58 20,12C20,16.42 16.42,20 12,20ZM12.5,7H11V13L16.25,16.15L17,14.92L12.5,12.25V7Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Add: ImageVector = ImageVector.Builder(
        name = "Add",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M19,13H13V19H11V13H5V11H11V5H13V11H19V13Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val AdminPanelSettings: ImageVector = ImageVector.Builder(
        name = "AdminPanelSettings",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M17,11C19.21,11 21,9.21 21,7C21,4.79 19.21,3 17,3C14.79,3 13,4.79 13,7C13,9.21 14.79,11 17,11ZM17,5C18.1,5 19,5.9 19,7C19,8.1 18.1,9 17,9C15.9,9 15,8.1 15,7C15,5.9 15.9,5 17,5ZM17,13C13.67,13 11,14.79 11,17V21H23V17C23,14.79 20.33,13 17,13ZM13,19V17.2C13,16.2 14.6,15.2 17,15.2C19.4,15.2 21,16.2 21,17.2V19H13ZM4,11H12V13H4V11ZM4,15H9V17H4V15ZM4,7H10V9H4V7Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val ArrowBack: ImageVector = ImageVector.Builder(
        name = "ArrowBack",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M20,11H7.8L13.4,5.4L12,4L4,12L12,20L13.4,18.6L7.8,13H20V11Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val ArrowDownward: ImageVector = ImageVector.Builder(
        name = "ArrowDownward",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M20,12L12,20L4,12H9V4H15V12H20Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val ArrowDropDown: ImageVector = ImageVector.Builder(
        name = "ArrowDropDown",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M7,10L12,15L17,10H7Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val ArrowUpward: ImageVector = ImageVector.Builder(
        name = "ArrowUpward",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M4,12L12,4L20,12H15V20H9V12H4Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Check: ImageVector = ImageVector.Builder(
        name = "Check",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M9,16.17L4.83,12L3.41,13.41L9,19L21,7L19.59,5.59L9,16.17Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val CheckCircle: ImageVector = ImageVector.Builder(
        name = "CheckCircle",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12,2C6.48,2 2,6.48 2,12C2,17.52 6.48,22 12,22C17.52,22 22,17.52 22,12C22,6.48 17.52,2 12,2ZM10,17L5,12L6.41,10.59L10,14.17L17.59,6.58L19,8L10,17Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Clear: ImageVector = ImageVector.Builder(
        name = "Clear",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M19,6.41L17.59,5L12,10.59L6.41,5L5,6.41L10.59,12L5,17.59L6.41,19L12,13.41L17.59,19L19,17.59L13.41,12L19,6.41Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Close: ImageVector = ImageVector.Builder(
        name = "Close",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M19,6.41L17.59,5L12,10.59L6.41,5L5,6.41L10.59,12L5,17.59L6.41,19L12,13.41L17.59,19L19,17.59L13.41,12L19,6.41Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val ConfirmationNumber: ImageVector = ImageVector.Builder(
        name = "ConfirmationNumber",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M22,10V6C22,4.9 21.1,4 20,4H4C2.9,4 2,4.9 2,6V10C3.1,10 4,10.9 4,12C4,13.1 3.1,14 2,14V18C2,19.1 2.9,20 4,20H20C21.1,20 22,19.1 22,18V14C20.9,14 20,13.1 20,12C20,10.9 20.9,10 22,10ZM11,18H9V16H11V18ZM11,14H9V10H11V14ZM11,8H9V6H11V8ZM15,18H13V16H15V18ZM15,14H13V10H15V14ZM15,8H13V6H15V8Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val ContentCopy: ImageVector = ImageVector.Builder(
        name = "ContentCopy",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M16,1H4C2.9,1 2,1.9 2,3V17H4V3H16V1ZM19,5H8C6.9,5 6,5.9 6,7V21C6,22.1 6.9,23 8,23H19C20.1,23 21,22.1 21,21V7C21,5.9 20.1,5 19,5ZM19,21H8V7H19V21Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Dashboard: ImageVector = ImageVector.Builder(
        name = "Dashboard",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M3,13H11V3H3V13ZM3,21H11V15H3V21ZM13,21H21V11H13V21ZM13,3V9H21V3H13Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val DataUsage: ImageVector = ImageVector.Builder(
        name = "DataUsage",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M13,2.05V4.05C17.39,4.55 20.5,8.28 20.5,12.5C20.5,16.72 17.39,20.45 13,20.95V22.95C18.57,22.43 23,17.81 23,12.5C23,7.19 18.57,2.57 13,2.05ZM11,22.95V20.95C6.61,20.45 3.5,16.72 3.5,12.5C3.5,8.28 6.61,4.55 11,4.05V2.05C5.43,2.57 1,7.19 1,12.5C1,17.81 5.43,22.43 11,22.95ZM12,7L7,14H11V18H13V14H17L12,7Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Delete: ImageVector = ImageVector.Builder(
        name = "Delete",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M6,19C6,20.1 6.9,21 8,21H16C17.1,21 18,20.1 18,19V7H6V19ZM19,4H15.5L14.5,3H9.5L8.5,4H5V6H19V4Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val DeleteSweep: ImageVector = ImageVector.Builder(
        name = "DeleteSweep",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M15,16H19V18H15V16ZM15,8H21V10H15V8ZM15,12H19V14H15V12ZM3,18C3,19.1 3.9,20 5,20H11C12.1,20 13,19.1 13,18V8H3V18ZM14,6H11.5L10.5,5H5.5L4.5,6H2V8H14V6Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Devices: ImageVector = ImageVector.Builder(
        name = "Devices",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M4,6H22V4H4C2.9,4 2,4.9 2,6V19H0V21H16V19H4V6ZM12,8H23V18H12V8ZM14,10V16H21V10H14Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Edit: ImageVector = ImageVector.Builder(
        name = "Edit",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M3,17.25V21H6.25L17.81,9.19L14.75,6.13L3,17.25ZM20.71,7.04C21.1,6.65 21.1,6.02 20.71,5.63L18.37,3.29C17.98,2.9 17.35,2.9 16.96,3.29L15.13,5.12L18.88,8.87L20.71,7.04Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Language: ImageVector = ImageVector.Builder(
        name = "Language",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M11.99,2C6.47,2 2,6.48 2,12C2,17.52 6.47,22 11.99,22C17.52,22 22,17.52 22,12C22,6.48 17.52,2 11.99,2ZM18.92,16H14.87C15.32,14.96 15.6,13.76 15.7,12.5H20.93C20.62,13.85 19.89,15.04 18.92,16ZM20.93,11H15.7C15.6,9.74 15.32,8.54 14.87,7.5H18.92C19.89,8.46 20.62,9.65 20.93,11ZM12,4.04C14.2,5.3 15.6,7.6 15.8,10H13.4C13.1,8.2 12.1,6.6 10.7,5.5C11.1,5 11.5,4.5 12,4.04ZM8.2,5.5C9.5,6.5 10.4,8.1 10.7,10H7.2C7.4,8.2 7.8,6.7 8.2,5.5ZM5.1,11H9.6C9.7,12.4 9.9,13.7 10.3,15H7.1C5.9,13.9 5.2,12.5 5.1,11ZM12,19.96C9.8,18.7 8.4,16.4 8.2,14H10.6C10.9,15.8 11.9,17.4 13.3,18.5C12.9,19 12.5,19.5 12,19.96Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val MoreVert: ImageVector = ImageVector.Builder(
        name = "MoreVert",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12,8C13.1,8 14,7.1 14,6C14,4.9 13.1,4 12,4C10.9,4 10,4.9 10,6C10,7.1 10.9,8 12,8ZM12,10C10.9,10 10,10.9 10,12C10,13.1 10.9,14 12,14C13.1,14 14,13.1 14,12C14,10.9 13.1,10 12,10ZM12,16C10.9,16 10,16.9 10,18C10,19.1 10.9,20 12,20C13.1,20 14,19.1 14,18C14,16.9 13.1,16 12,16Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val NetworkCheck: ImageVector = ImageVector.Builder(
        name = "NetworkCheck",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12,2C6.48,2 2,6.48 2,12C2,17.52 6.48,22 12,22C17.52,22 22,17.52 22,12C22,6.48 17.52,2 12,2ZM10,17.93C7.06,17.43 4.75,15.04 4.22,12H6.26C6.72,13.92 8.21,15.48 10,15.9V17.93ZM10,13.96C9.17,13.53 8.5,12.82 8.13,11.94C8.05,11.66 8,11.34 8,11C8,10.66 8.05,10.34 8.13,10.06L10,12V13.96ZM19.83,14.5C19.24,15.97 18.34,17.25 17.24,18.25L15.81,16.81C16.64,16.04 17.3,15.06 17.73,13.94L19.83,14.5ZM16,11C16,13.31 14.31,15 12,15C9.69,15 8,13.31 8,11C8,8.69 9.69,7 12,7C14.31,7 16,8.69 16,11ZM19.78,12H17.74C17.28,10.08 15.79,8.52 14,8.1V6.07C16.94,6.57 19.25,8.96 19.78,12Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val OpenInBrowser: ImageVector = ImageVector.Builder(
        name = "OpenInBrowser",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M19,4H5C3.89,4 3,4.9 3,6V18C3,19.1 3.89,20 5,20H8V18H5V8H19V18H16V20H19C20.11,20 21,19.1 21,18V6C21,4.9 20.11,4 19,4ZM12,11H2V13H12L10,15L11.41,16.41L16.83,11L11.41,5.59L10,7L12,11Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val PlayArrow: ImageVector = ImageVector.Builder(
        name = "PlayArrow",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M8,5V19L19,12L8,5Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val PostAdd: ImageVector = ImageVector.Builder(
        name = "PostAdd",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M17,19.2C15.9,19.2 15,20.1 15,21.2C15,22.3 15.9,23.2 17,23.2C18.1,23.2 19,22.3 19,21.2C19,20.1 18.1,19.2 17,19.2ZM20,2H4C2.9,2 2,2.9 2,4V20C2,21.1 2.9,22 4,22H11.2V20H4V4H20V11.2H22V4C22,2.9 21.1,2 20,2ZM11.2,15.2H13.2V17.2H11.2V15.2ZM11.2,11.2H13.2V13.2H11.2V11.2ZM11.2,7.2H17.2V9.2H11.2V7.2ZM19,13V16H16V18H19V21H21V18H24V16H21V13H19Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val PowerSettingsNew: ImageVector = ImageVector.Builder(
        name = "PowerSettingsNew",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M13,3H11V13H13V3ZM17.83,5.17L16.41,6.59C18.47,8.65 19.5,11.41 19.07,14.27C18.53,17.91 15.36,20.82 11.5,21.17C6.36,21.65 2,17.54 2,12.5C2,9.58 3.44,6.9 5.77,5.06L7.17,6.47C5.24,7.95 4,10.37 4,12.99C4,16.86 7.14,20 11,20C14.86,20 18,16.86 18,13C18,10.38 16.76,7.96 14.83,6.47L17.83,5.17Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Print: ImageVector = ImageVector.Builder(
        name = "Print",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M19,8H5C3.34,8 2,9.34 2,11V17H6V21H18V17H22V11C22,9.34 20.66,8 19,8ZM16,19H8V14H16V19ZM19,12C18.45,12 18,11.55 18,11C18,10.45 18.45,10 19,10C19.55,10 20,10.45 20,11C20,11.55 19.55,12 19,12ZM18,3H6V7H18V3Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val QrCode: ImageVector = ImageVector.Builder(
        name = "QrCode",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M3,11H11V3H3V11ZM5,5H9V9H5V5ZM3,21H11V13H3V21ZM5,15H9V19H5V15ZM13,3V11H21V3H13ZM15,5H19V9H15V5ZM15,11H17V13H15V11ZM19,11H21V13H19V11ZM13,15H15V17H13V15ZM15,17H17V19H15V17ZM17,15H21V17H17V15ZM19,19H21V21H19V19ZM13,19H17V21H13V19Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val QrCode2: ImageVector = ImageVector.Builder(
        name = "QrCode2",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M3,11H11V3H3V11ZM5,5H9V9H5V5ZM3,21H11V13H3V21ZM5,15H9V19H5V15ZM15,3H21V9H15V3ZM17,5H19V7H17V5ZM13,13H15V15H13V13ZM17,13H21V15H17V13ZM13,17H15V21H13V17ZM17,17H21V21H17V17Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Refresh: ImageVector = ImageVector.Builder(
        name = "Refresh",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M17.65,6.35C16.2,4.9 14.21,4 12,4C7.58,4 4,7.58 4,12C4,16.42 7.58,20 12,20C15.73,20 18.84,17.45 19.73,14H17.65C16.83,16.33 14.61,18 12,18C8.69,18 6,15.31 6,12C6,8.69 8.69,6 12,6C13.66,6 15.14,6.69 16.22,7.78L13,11H20V4L17.65,6.35Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Save: ImageVector = ImageVector.Builder(
        name = "Save",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M17,3H5C3.9,3 3,3.9 3,5V19C3,20.1 3.9,21 5,21H19C20.1,21 21,20.1 21,19V7L17,3ZM12,19C10.34,19 9,17.66 9,16C9,14.34 10.34,13 12,13C13.66,13 15,14.34 15,16C15,17.66 13.66,19 12,19ZM15,9H6V6H15V9Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Search: ImageVector = ImageVector.Builder(
        name = "Search",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M15.5,14H14.71L14.43,13.73C15.41,12.59 16,11.11 16,9.5C16,5.91 13.09,3 9.5,3C5.91,3 3,5.91 3,9.5C3,13.09 5.91,16 9.5,16C11.11,16 12.59,15.41 13.73,14.43L14,14.71V15.5L19,20.5L20.5,19L15.5,14ZM9.5,14C7.01,14 5,11.99 5,9.5C5,7.01 7.01,5 9.5,5C11.99,5 14,7.01 14,9.5C14,11.99 11.99,14 9.5,14Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Security: ImageVector = ImageVector.Builder(
        name = "Security",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12,1L3,5V11C3,16.55 6.84,21.74 12,23C17.16,21.74 21,16.55 21,11V5L12,1ZM12,3.44L19,6.46V11C19,15.24 16.2,19.09 12,20.72V3.44Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Settings: ImageVector = ImageVector.Builder(
        name = "Settings",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M19.14,12.94C19.18,12.64 19.2,12.32 19.2,12C19.2,11.68 19.18,11.36 19.14,11.06L21.16,9.48C21.34,9.34 21.38,9.08 21.28,8.87L19.28,5.13C19.18,4.92 18.95,4.8 18.72,4.88L16.38,5.8C15.88,5.42 15.34,5.12 14.76,4.9L14.4,2.4C14.36,2.17 14.16,2 13.92,2H10.08C9.84,2 9.64,2.17 9.6,2.4L9.24,4.9C8.66,5.12 8.12,5.42 7.62,5.8L5.28,4.88C5.05,4.8 4.82,4.92 4.72,5.13L2.72,8.87C2.62,9.08 2.66,9.34 2.84,9.48L4.86,11.06C4.82,11.36 4.8,11.68 4.8,12C4.8,12.32 4.82,12.64 4.86,12.94L2.84,14.52C2.66,14.66 2.62,14.92 2.72,15.13L4.72,18.87C4.82,19.08 5.05,19.2 5.28,19.12L7.62,18.2C8.12,18.58 8.66,18.88 9.24,19.1L9.6,21.6C9.64,21.83 9.84,22 10.08,22H13.92C14.16,22 14.36,21.83 14.4,21.6L14.76,19.1C15.34,18.88 15.88,18.58 16.38,18.2L18.72,19.12C18.95,19.2 19.18,19.08 19.28,18.87L21.28,15.13C21.38,14.92 21.34,14.66 21.16,14.52L19.14,12.94ZM12,15.6C10.02,15.6 8.4,13.98 8.4,12C8.4,10.02 10.02,8.4 12,8.4C13.98,8.4 15.6,10.02 15.6,12C15.6,13.98 13.98,15.6 12,15.6Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Share: ImageVector = ImageVector.Builder(
        name = "Share",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M18,16.08C17.24,16.08 16.56,16.38 16.04,16.87L8.91,12.76C8.97,12.51 9,12.26 9,12C9,11.74 8.97,11.49 8.91,11.24L16.04,7.13C16.56,7.62 17.24,7.92 18,7.92C19.66,7.92 21,6.58 21,4.92C21,3.26 19.66,1.92 18,1.92C16.34,1.92 15,3.26 15,4.92C15,5.18 15.03,5.43 15.09,5.68L7.96,9.79C7.44,9.3 6.76,9 6,9C4.34,9 3,10.34 3,12C3,13.66 4.34,15 6,15C6.76,15 7.44,14.7 7.96,14.21L15.09,18.32C15.03,18.57 15,18.82 15,19.08C15,20.74 16.34,22.08 18,22.08C19.66,22.08 21,20.74 21,19.08C21,17.42 19.66,16.08 18,16.08Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Shield: ImageVector = ImageVector.Builder(
        name = "Shield",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12,1L3,5V11C3,16.55 6.84,21.74 12,23C17.16,21.74 21,16.55 21,11V5L12,1Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Speed: ImageVector = ImageVector.Builder(
        name = "Speed",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12,3C8.13,3 5,6.13 5,10C5,13.87 8.13,17 12,17C15.23,17 16.89,14.7 15.54,12.57L13.71,14.4C12.61,16.18 10.5,17.11 8.47,16.61C6.44,16.11 4.95,14.24 5,12.14C5.05,10.04 6.61,8.14 9,8C9,8 9.5,5 12,5C14.5,5 15,8 15,8C16.64,8.14 18.05,8.84 19,9.95L20.38,8.57C19.68,7.87 18.9,7.3 18,6.9C16.67,4.6 14.48,3 12,3ZM12,7C10.9,7 10,7.9 10,9C10,10.1 10.9,11 12,11C13.1,11 14,10.1 14,9C14,7.9 13.1,7 12,7ZM12,19C9.5,19 7.3,17.8 5.8,15.9L4.6,17.1C6.4,19.5 9.1,21 12,21C14.9,21 17.6,19.5 19.4,17.1L18.2,15.9C16.7,17.8 14.5,19 12,19Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Terminal: ImageVector = ImageVector.Builder(
        name = "Terminal",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M20,4H4C2.9,4 2,4.9 2,6V18C2,19.1 2.9,20 4,20H20C21.1,20 22,19.1 22,18V6C22,4.9 21.1,4 20,4ZM11,15L6.5,10.5L11,6L12.4,7.4L9.3,10.5L12.4,13.6L11,15ZM18,16H12V14H18V16Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Visibility: ImageVector = ImageVector.Builder(
        name = "Visibility",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12,4.5C7,4.5 2.73,7.61 1,12C2.73,16.39 7,19.5 12,19.5C17,19.5 21.27,16.39 23,12C21.27,7.61 17,4.5 12,4.5ZM12,17C9.24,17 7,14.76 7,12C7,9.24 9.24,7 12,7C14.76,7 17,9.24 17,12C17,14.76 14.76,17 12,17ZM12,9C10.34,9 9,10.34 9,12C9,13.66 10.34,15 12,15C13.66,15 15,13.66 15,12C15,10.34 13.66,9 12,9Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val VisibilityOff: ImageVector = ImageVector.Builder(
        name = "VisibilityOff",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12,6.5C14.76,6.5 17,8.74 17,11.5C17,12.16 16.85,12.79 16.58,13.35L19.65,16.42C21.09,15.14 22.24,13.65 23,12C21.27,7.61 17,4.5 12,4.5C10.73,4.5 9.52,4.7 8.39,5.05L10.81,7.47C11.18,7.48 11.58,7.5 12,7.5ZM3.27,2L2,3.27L4.74,6.01C2.96,7.47 1.53,9.56 1,12C2.73,16.39 7,19.5 12,19.5C13.68,19.5 15.28,19.11 16.73,18.4L20.73,22.4L22,21.13L3.27,2ZM6.53,8.8C6.2,9.62 6,10.53 6,11.5C6,14.26 8.24,16.5 11,16.5C11.97,16.5 12.88,16.3 13.7,15.97L6.53,8.8Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val VpnKey: ImageVector = ImageVector.Builder(
        name = "VpnKey",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12.65,10C11.83,7.67 9.61,6 7,6C3.69,6 1,8.69 1,12C1,15.31 3.69,18 7,18C9.61,18 11.83,16.33 12.65,14H15V17H18V14H22V11H12.65ZM7,15C5.34,15 4,13.66 4,12C4,10.34 5.34,9 7,9C8.66,9 10,10.34 10,12C10,13.66 8.66,15 7,15Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Warning: ImageVector = ImageVector.Builder(
        name = "Warning",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M1,21H23L12,2L1,21ZM13,18H11V16H13V18ZM13,14H11V10H13V14Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val Wifi: ImageVector = ImageVector.Builder(
        name = "Wifi",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M1,9L3.6,11.6C8.4,6.8 15.6,6.8 20.4,11.6L23,9C16.9,2.9 7.1,2.9 1,9ZM6.4,14.4L9,17C10.7,15.3 13.3,15.3 15,17L17.6,14.4C14,10.8 10,10.8 6.4,14.4ZM12,21L14.2,18.8C13.1,17.7 10.9,17.7 9.8,18.8L12,21Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()

    val WifiTethering: ImageVector = ImageVector.Builder(
        name = "WifiTethering",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(
        pathData = PathParser().parsePathString("M12,11C10.34,11 9,12.34 9,14C9,15.66 10.34,17 12,17C13.66,17 15,15.66 15,14C15,12.34 13.66,11 12,11ZM12,3C6.48,3 2,7.48 2,13C2,16.13 3.44,18.94 5.66,20.76L6.99,19.42C5.18,17.93 4,15.62 4,13C4,8.58 7.58,5 12,5C16.42,5 20,8.58 20,13C20,15.62 18.82,17.93 17.01,19.42L18.34,20.76C20.56,18.94 22,16.13 22,13C22,7.48 17.52,3 12,3ZM12,7C8.69,7 6,9.69 6,13C6,14.87 6.85,16.53 8.17,17.69L9.5,16.35C8.56,15.65 8,14.4 8,13C8,10.79 9.79,9 12,9C14.21,9 16,10.79 16,13C16,14.4 15.44,15.65 14.5,16.35L15.83,17.69C17.15,16.53 18,14.87 18,13C18,9.69 15.31,7 12,7Z").toNodes(),
        fill = SolidColor(Color.White)
    ).build()
}
