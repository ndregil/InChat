import json

content = open('public/assets/aistudio/smiles_0b6f07fd.txt', encoding='utf-8', errors='ignore').read()
items = []
for line in content.split('\n'):
    for p in line.split('\t'):
        p_clean = p.strip()
        if p_clean and p_clean not in items:
            items.append(p_clean)

valid_items = [x for x in items if len(x) <= 20 and '\'' not in x]

cat1 = [x for x in valid_items if x.startswith(':') or x.startswith('=') or x.startswith(';') or x.startswith('8') or x.startswith('B') or x.startswith('(') or x.startswith('^') or x.startswith('+') or x.startswith('0') or x.startswith('O') or x.startswith('-') or x.startswith('>') or x.startswith('3') or x.startswith('?')]
cat2 = [x for x in valid_items if x.startswith('*')]
cat3 = [x for x in valid_items if x not in cat1 and x not in cat2]

c1_str = ',\n            '.join([json.dumps(x) for x in cat1])
c2_str = ',\n            '.join([json.dumps(x) for x in cat2])
c3_str = ',\n            '.join([json.dumps(x) for x in cat3])

code = f'''package com.ndregil.inchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class EmojiCategory(
    val title: String,
    val emojis: List<String>
)

val EMOJI_CATEGORIES = listOf(
    EmojiCategory(
        "Emotikon & Simbol",
        listOf(
            {c1_str}
        )
    ),
    EmojiCategory(
        "Aksi & Reaksi (*)",
        listOf(
            {c2_str}
        )
    ),
    EmojiCategory(
        "Lainnya",
        listOf(
            {c3_str}
        )
    )
)

@Composable
fun EmojiKeyboard(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategoryIndex by remember {{ mutableStateOf(0) }}
    val category = EMOJI_CATEGORIES[selectedCategoryIndex]

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScrollableTabRow(
                selectedTabIndex = selectedCategoryIndex,
                edgePadding = 8.dp,
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                divider = {{}}
            ) {
                EMOJI_CATEGORIES.forEachIndexed {{ index, cat ->
                    Tab(
                        selected = selectedCategoryIndex == index,
                        onClick = {{ selectedCategoryIndex = index }},
                        text = {{ Text(cat.title, fontSize = 12.sp) }},
                        modifier = Modifier.testTag("emoji_tab_\${cat.title}")
                    )
                }}
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 64.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(category.emojis) {{ emoji ->
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {{ onEmojiSelected(emoji) }}
                            .padding(horizontal = 4.dp)
                            .testTag("emoji_item_\$emoji"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = emoji,
                            fontSize = 13.sp,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }}
            }
        }
    }
}
'''

with open('ui-components/src/main/java/com/ndregil/inchat/ui/components/EmojiKeyboard.kt', 'w') as f:
    f.write(code)
print('Successfully generated EmojiKeyboard.kt')
