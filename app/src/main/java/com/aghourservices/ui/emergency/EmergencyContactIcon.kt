package com.aghourservices.ui.emergency

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.LocalPolice
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Traffic
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.GasMeter
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.aghourservices.data.emergency.EmergencyContactIcon

@Composable
internal fun EmergencyContactIconView(
    icon: EmergencyContactIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(icon.imageVector(), contentDescription = contentDescription, modifier = modifier, tint = tint)
}

internal fun EmergencyContactIcon.imageVector(): ImageVector = when (this) {
    EmergencyContactIcon.PHONE -> Icons.Outlined.Phone
    EmergencyContactIcon.AMBULANCE -> Icons.Outlined.MedicalServices
    EmergencyContactIcon.POLICE -> Icons.Outlined.LocalPolice
    EmergencyContactIcon.FIRE -> Icons.Outlined.LocalFireDepartment
    EmergencyContactIcon.HOSPITAL -> Icons.Outlined.LocalHospital
    EmergencyContactIcon.STATION -> Icons.Outlined.LocalPolice
    EmergencyContactIcon.ELECTRICITY -> Icons.Outlined.ElectricBolt
    EmergencyContactIcon.GOVERNMENT -> Icons.Outlined.AccountBalance
    EmergencyContactIcon.WATER -> Icons.Outlined.WaterDrop
    EmergencyContactIcon.GAS -> Icons.Outlined.GasMeter
    EmergencyContactIcon.SEWAGE -> Icons.Outlined.WaterDrop
    EmergencyContactIcon.TRAFFIC -> Icons.Outlined.Traffic
    EmergencyContactIcon.HIGHWAY -> Icons.Outlined.Traffic
    EmergencyContactIcon.CHILD -> Icons.Outlined.ChildCare
    EmergencyContactIcon.HEALTH -> Icons.Outlined.MedicalServices
    EmergencyContactIcon.SUPPORT -> Icons.Outlined.SupportAgent
    EmergencyContactIcon.COMPLAINTS -> Icons.Outlined.ReportProblem
    EmergencyContactIcon.TELECOM -> Icons.Outlined.Phone
}
