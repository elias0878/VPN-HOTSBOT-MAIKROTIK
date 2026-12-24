package com.agon.app.ui.screens
import com.agon.app.ui.icons.AppIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherStatus
import com.agon.app.ui.components.BatchGeneratorDialog
import com.agon.app.ui.components.CustomVoucherCreatorDialog
import com.agon.app.ui.components.PrintVouchersDialog
import com.agon.app.ui.components.VoucherCard
import com.agon.app.ui.components.VoucherEditDialog
import com.agon.app.ui.theme.MikroTikCyan
import com.agon.app.ui.theme.MikroTikRed
import com.agon.app.ui.theme.RouterOsNavyCard
import com.agon.app.ui.theme.RouterOsNavyDark
import com.agon.app.viewmodel.MainViewModel

@Composable
fun VouchersScreen(viewModel: MainViewModel) {
    val vouchers by viewModel.filteredVouchers.collectAsState()
    val rawVouchers by viewModel.vouchers.collectAsState()
    val profiles by viewModel.profiles.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val currentFilter by viewModel.statusFilter.collectAsState()

    var showBatchDialog by remember { mutableStateOf(false) }
    var showCustomVoucherDialog by remember { mutableStateOf(false) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }
    var editingVoucher by remember { mutableStateOf<Voucher?>(null) }

    Scaffold(
        floatingActionButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FloatingActionButton(
                    onClick = { showBatchDialog = true },
                    containerColor = RouterOsNavyCard,
                    contentColor = MikroTikCyan
                ) {
                    Icon(AppIcons.ConfirmationNumber, contentDescription = "Batch Generate")
                }
                FloatingActionButton(
                    onClick = { showCustomVoucherDialog = true },
                    containerColor = MikroTikCyan,
                    contentColor = Color.White
                ) {
                    Icon(AppIcons.Add, contentDescription = "New Custom Voucher")
                }
            }
        },
        containerColor = RouterOsNavyDark
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Search Bar & Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text("Search PIN, profile, IP...") },
                    leadingIcon = { Icon(AppIcons.Search, null, tint = MikroTikCyan) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(AppIcons.Clear, null)
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = RouterOsNavyCard,
                        unfocusedContainerColor = RouterOsNavyCard,
                        focusedBorderColor = MikroTikCyan,
                        unfocusedBorderColor = Color(0xFF334155)
                    )
                )

                IconButton(
                    onClick = { showPrintDialog = true },
                    modifier = Modifier
                        .background(RouterOsNavyCard, RoundedCornerShape(12.dp))
                        .size(50.dp)
                ) {
                    Icon(AppIcons.Print, contentDescription = "Print/Share", tint = MikroTikCyan)
                }

                IconButton(
                    onClick = { showDeleteAllConfirm = true },
                    modifier = Modifier
                        .background(RouterOsNavyCard, RoundedCornerShape(12.dp))
                        .size(50.dp)
                ) {
                    Icon(AppIcons.DeleteSweep, contentDescription = "Clear All", tint = MikroTikRed)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        title = "All (${rawVouchers.size})",
                        isSelected = currentFilter == null,
                        onClick = { viewModel.setStatusFilter(null) }
                    )
                }
                item {
                    FilterChip(
                        title = "Unused (${rawVouchers.count { it.status == VoucherStatus.UNUSED }})",
                        isSelected = currentFilter == VoucherStatus.UNUSED,
                        onClick = { viewModel.setStatusFilter(VoucherStatus.UNUSED) }
                    )
                }
                item {
                    FilterChip(
                        title = "Active (${rawVouchers.count { it.status == VoucherStatus.ACTIVE }})",
                        isSelected = currentFilter == VoucherStatus.ACTIVE,
                        onClick = { viewModel.setStatusFilter(VoucherStatus.ACTIVE) }
                    )
                }
                item {
                    FilterChip(
                        title = "Expired (${rawVouchers.count { it.status == VoucherStatus.EXPIRED }})",
                        isSelected = currentFilter == VoucherStatus.EXPIRED,
                        onClick = { viewModel.setStatusFilter(VoucherStatus.EXPIRED) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Vouchers List
            if (vouchers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = AppIcons.ConfirmationNumber,
                            contentDescription = null,
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No Vouchers Found",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tap + to create a custom voucher or batch generate",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 90.dp)
                ) {
                    items(vouchers, key = { it.id }) { voucher ->
                        VoucherCard(
                            voucher = voucher,
                            onRevoke = { viewModel.revokeVoucher(voucher.code) },
                            onDelete = { viewModel.deleteVoucher(voucher.id) },
                            onExtend = { mins -> viewModel.extendVoucher(voucher.code, mins) },
                            onExtendData = { mb -> viewModel.extendVoucherData(voucher.code, mb) },
                            onEdit = { editingVoucher = voucher }
                        )
                    }
                }
            }
        }
    }

    if (showCustomVoucherDialog) {
        CustomVoucherCreatorDialog(
            onDismiss = { showCustomVoucherDialog = false },
            onCreate = { voucher ->
                viewModel.createCustomVoucher(voucher)
            }
        )
    }

    if (showBatchDialog) {
        BatchGeneratorDialog(
            profiles = profiles,
            onDismiss = { showBatchDialog = false },
            onGenerate = { count, profile, prefix, length, notes ->
                viewModel.generateBatchVouchers(count, profile, prefix, length, notes)
            }
        )
    }

    if (showPrintDialog) {
        PrintVouchersDialog(
            vouchers = vouchers,
            onDismiss = { showPrintDialog = false }
        )
    }

    editingVoucher?.let { voucher ->
        VoucherEditDialog(
            voucher = voucher,
            profiles = profiles,
            onDismiss = { editingVoucher = null },
            onSave = { profileName, timeLimitMinutes, dataLimitMb, downloadSpeedKbps, uploadSpeedKbps, simultaneousDevices, status, notes ->
                viewModel.editVoucher(
                    code = voucher.code,
                    profileName = profileName,
                    timeLimitMinutes = timeLimitMinutes,
                    dataLimitMb = dataLimitMb,
                    downloadSpeedKbps = downloadSpeedKbps,
                    uploadSpeedKbps = uploadSpeedKbps,
                    simultaneousDevices = simultaneousDevices,
                    status = status,
                    customerNotes = notes
                )
            },
            onExtendTime = { mins -> viewModel.extendVoucher(voucher.code, mins) },
            onExtendData = { mb -> viewModel.extendVoucherData(voucher.code, mb) }
        )
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text("Delete All Vouchers?") },
            text = { Text("This will permanently clear all generated vouchers and reset status.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAllVouchers()
                        showDeleteAllConfirm = false
                    }
                ) {
                    Text("Delete All", color = MikroTikRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun FilterChip(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .background(
                if (isSelected) MikroTikCyan else RouterOsNavyCard,
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
