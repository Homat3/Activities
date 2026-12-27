package team.notefold.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import team.notefold.NoteModel
import team.notefold.domain.ReadingCheck

@Composable fun ReadingChoices(check:ReadingCheck,text:String,vm:NoteModel){
    val rows=remember(check){check.differences()}
    val selected=remember(text){text.lines()}
    Panel(color=Peach,inset=12) {
        CopyText(if(rows.firstOrNull()?.index==-1)"两次识别的分行不同" else "有 ${rows.size} 行读法不同",color=Warm,bold=true)
        Hint("两种尺寸各识别一次，默认保留首次读法。请对照图片选择，也可以在下方直接改正文。",color=Warm)
        rows.forEachIndexed { i,row ->
            CopyText(if(row.index<0)"选择整份文字" else "第 ${row.index+1} 行",color=Warm,size=13,bold=true)
            val current=if(row.index<0)text else selected.getOrNull(row.index)
            listOf(row.primary,row.second).forEachIndexed { v,t->
                val on=current==t
                Row(Modifier.fillMaxWidth().clip(Small).background(White)
                    .testTag("reading-$i-$v").clickable{vm.chooseReading(row,v==1)}.padding(end=7.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    RadioButton(on,onClick={vm.chooseReading(row,v==1)})
                    CopyText(t,Modifier.weight(1f),if(on)Blue else Ink,14,on)
                }
            }
        }
        Secondary("完成文字核对",Modifier.fillMaxWidth()){vm.finishReading()}
    }
}
