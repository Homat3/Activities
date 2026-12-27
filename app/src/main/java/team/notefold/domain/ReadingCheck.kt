package team.notefold.domain

data class Difference(val index:Int,val primary:String,val second:String)

/** Never silently align two different line breaks. Whole versions then stay selectable. */
data class ReadingCheck(val first:String,val alternate:String) {
    fun differences():List<Difference> {
        val a=first.lines();val b=alternate.lines()
        if(a.size!=b.size || a.size>120)return listOf(Difference(-1,first,alternate))
        return a.indices.filter { a[it]!=b[it] }.map { Difference(it,a[it],b[it]) }
    }
    fun select(text:String,row:Difference,useSecond:Boolean):String {
        val value=if(useSecond)row.second else row.primary
        if(row.index<0)return value
        val list=text.lines().toMutableList()
        requireValid(list.getOrNull(row.index) in listOf(row.primary,row.second),"正文已改动，请直接在正文校对")
        list[row.index]=value
        val updated=list.joinToString("\n")
        requireValid(updated.length<=MAX_INPUT,"文字超出限制，请缩短通知")
        return updated
    }
}
