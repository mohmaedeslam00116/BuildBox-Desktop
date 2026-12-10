package com.buildbox.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * Modular UI Components for BuildBox AI Agent Harness:
 * - HarnessMemoryDrawer (HAX G12, G13, G16, G17)
 * - HarnessCapabilitiesGuideModal (PAIR: Go Beyond In-the-Moment Explanations)
 * - HarnessDiffPreviewDialog (HAX G9 & PAIR: Inspect diff before pushing or reverting)
 */
@Composable
fun HarnessMemoryDrawer(
    memories: List<HarnessMemoryEntry>,
    isMemoryEnabled: Boolean,
    workspacePath: String,
    onToggleMemoryEnabled: () -> Unit,
    onAddMemory: (String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearWorkspaceMemories: () -> Unit
) {
    var draftMemory by remember { mutableStateOf("") }

    Surface(
        color = DesktopColors.Surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Psychology, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(15.dp))
                    Text(
                        "ذاكرة مساحة العمل (${memories.size})",
                        color = DesktopColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isMemoryEnabled) DesktopColors.SuccessContainer.copy(alpha = 0.6f) else DesktopColors.SurfaceVariant,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (isMemoryEnabled) DesktopColors.SuccessGreen.copy(alpha = 0.4f) else DesktopColors.BorderSubtle),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable { onToggleMemoryEnabled() }
                    ) {
                        Text(
                            if (isMemoryEnabled) "الذاكرة: مفعّلة" else "الذاكرة: متوقفة",
                            color = if (isMemoryEnabled) DesktopColors.SuccessGreen else DesktopColors.TextMuted,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (memories.isNotEmpty() && workspacePath.isNotBlank()) {
                        Text(
                            "مسح ذاكرة المشروع",
                            color = DesktopColors.ErrorRed,
                            fontSize = 11.sp,
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).clickable { onClearWorkspaceMemories() }
                        )
                    }
                }
            }

            Text(
                "تُحقن هذه الحقائق في نهاية المهمة (Tail Context) لتجنب تكرار تعليماتك. إيقافها يمنع حفظ أو إرسال أي ذاكرة جديدة.",
                color = DesktopColors.TextMuted,
                fontSize = 10.5.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = DesktopColors.Background,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesktopColors.Border),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        if (draftMemory.isEmpty()) {
                            Text("أضف قاعدة أو تفضيل للمشروع (مثال: استخدم Java 21 و Gradle KTS)...", color = DesktopColors.TextMuted, fontSize = 11.5.sp)
                        }
                        BasicTextField(
                            value = draftMemory,
                            onValueChange = { draftMemory = it },
                            textStyle = TextStyle(color = DesktopColors.TextPrimary, fontSize = 11.5.sp),
                            cursorBrush = SolidColor(DesktopColors.BrandIndigoLight),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                DesktopOutlinedButton(
                    text = "حفظ",
                    icon = Icons.Default.Add,
                    enabled = isMemoryEnabled && draftMemory.isNotBlank(),
                    onClick = {
                        onAddMemory(draftMemory)
                        draftMemory = ""
                    }
                )
            }

            if (memories.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    memories.forEach { mem ->
                        Surface(
                            color = DesktopColors.SurfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    mem.summary,
                                    color = DesktopColors.TextPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Default.Delete,
                                    "حذف",
                                    tint = DesktopColors.TextMuted,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .clickable { onDeleteMemory(mem.id) }
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = DesktopColors.BorderSubtle, thickness = 1.dp)
        }
    }
}

@Composable
fun HarnessCapabilitiesGuideModal(
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GuideSectionItem(
                    title = "2. مستويات الأتمتة الثلاثة (Safe / Ask / Turbo)",
                    body = "• Safe: استكشاف وتحليل فقط؛ يرفض أي تعديل أو أمر خطير.\n• Ask: يطلب موافقتك قبل تعديل الملفات الحساسة أو تشغيل الأوامر.\n• Turbo: تنفيذ تلقائي كامل — يُنصح بمراجعة التغييرات من شريط 'تغييرات' قبل الرفع."
                )
                GuideSectionItem(
                    title = "3. التراجع الفوري وإلغاء التنفيذ (Esc)",
                    body = "يمكنك إيقاف أي جولة نشطة فوراً بالضغط على Esc، أو التراجع عن أي ملف عدّله الوكيل بنقرة واحدة من قائمة التغييرات أو معاينة الفروقات (Diff)."
                )
                GuideSectionItem(
                    title = "4. الخصوصية، الذاكرة، وسجل التدقيق",
                    body = "جميع سجلات التدقيق والتقييمات وذاكرة المشروع تُحفظ محلياً على جهازك فقط (~/.buildbox-desktop)، ويمكنك إيقافها أو مسحها في أي لحظة من أدراج Trace والذاكرة."
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    DesktopOutlinedButton(text = "فهمت", onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun GuideSectionItem(title: String, body: String) {
    Surface(
        color = DesktopColors.Background,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = DesktopColors.BrandIndigoLight, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = DesktopColors.TextSecondary, fontSize = 11.5.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
fun HarnessDiffPreviewDialog(
    fileChange: WorkspaceFileChange,
    diffText: String,
    onRevert: () -> Unit,
    onAttachComment: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var lineComment by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = DesktopColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, DesktopColors.Border),
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "\u200E${fileChange.statusCode}  ${fileChange.path}",
                        color = DesktopColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        Icons.Default.Close,
                        "إغلاق",
                        tint = DesktopColors.TextSecondary,
                        modifier = Modifier.size(18.dp).pointerHoverIcon(PointerIcon.Hand).clickable { onDismiss() }
                    )
                }

                Surface(
                    color = DesktopColors.Background,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 420.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = diffText.ifBlank { "لا توجد فروقات نصية متاحة (ملف جديد أو ثنائي)." },
                            color = DesktopColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState())
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = DesktopColors.Background,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, DesktopColors.Border),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            if (lineComment.isEmpty()) {
                                Text("أضف ملاحظة على هذا الملف لإرسالها للوكيل...", color = DesktopColors.TextMuted, fontSize = 11.sp)
                            }
                            BasicTextField(
                                value = lineComment,
                                onValueChange = { lineComment = it },
                                textStyle = TextStyle(color = DesktopColors.TextPrimary, fontSize = 11.5.sp),
                                cursorBrush = SolidColor(DesktopColors.BrandIndigoLight),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    DesktopOutlinedButton(
                        text = "إرفاق للمرسل",
                        icon = Icons.Default.Add,
                        enabled = lineComment.isNotBlank(),
                        onClick = {
                            onAttachComment(lineComment.trim())
                            lineComment = ""
                            onDismiss()
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.HelpOutline, null, tint = DesktopColors.BrandIndigoLight, modifier = Modifier.size(18.dp))
                        Text("دليل قدرات الوكيل والتحكم الآمن", color = DesktopColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Icon(
                        Icons.Default.Close,
                        "إغلاق",
                        tint = DesktopColors.TextSecondary,
                        modifier = Modifier.size(18.dp).pointerHoverIcon(PointerIcon.Hand).clickable { onDismiss() }
                    )
                }

                GuideSectionItem(
                    title = "1. بروتوكول ACP ثنائي الاتجاه مقابل Headless",
                    body = "عند توفر ACP (في Antigravity أو codex-acp أو OpenCode)، يتواصل التطبيق مع الوكيل في جلسة مستمرة مع بوابات موافقة تفاعلية وحماية صارمة لمسارات الملفات داخل مجلد المشروع فقط."
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DesktopOutlinedButton(
                        text = "تراجع عن هذا الملف",
                        icon = Icons.Default.Undo,
                        onClick = {
                            onRevert()
                            onDismiss()
                        }
                    )
                    DesktopOutlinedButton(text = "إغلاق", onClick = onDismiss)
                }
            }
        }
    }
}
