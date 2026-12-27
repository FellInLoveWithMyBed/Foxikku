package tachiyomi.domain.items.chapter.interactor

import tachiyomi.domain.items.chapter.model.Chapter

class ShouldUpdateDbChapter {

    fun await(dbChapter: Chapter, sourceChapter: Chapter): Boolean {
        return dbChapter.scanlator != sourceChapter.scanlator ||
            dbChapter.name != sourceChapter.name ||
            dbChapter.dateUpload != sourceChapter.dateUpload ||
            dbChapter.chapterNumber != sourceChapter.chapterNumber ||
            dbChapter.sourceOrder != sourceChapter.sourceOrder ||
            // FOX --> a changed memo means the source needs the chapter row updated.
            dbChapter.memo != sourceChapter.memo
            // FOX <--
    }
}
