package com.ndregil.inchat

import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testQuoteRegexes() {
    val legacyRegex = Regex("""^@([^\s(]+)\s*\([^)]+\)\s*"([^"]*)"\s*\n*([\s\S]*)""")
    val text1 = "@user (16.12.2026 12:00:00) \"Hello world\"\n\nMy reply"
    val m1 = legacyRegex.find(text1)
    assertNotNull(m1)
    assertEquals("user", m1!!.groupValues[1])
    assertEquals("Hello world", m1.groupValues[2])
    assertEquals("My reply", m1.groupValues[3].trim())

    val text2 = "Just normal message"
    val m2 = legacyRegex.find(text2)
    assertNull(m2)

    val quoteLines = Regex("""^(?:>\s*[^:\n]+:\s*[^\n]*\n*|>+[^\n]*\n*)+""")
    val text3 = "> user: quote\nreply"
    val m3 = quoteLines.find(text3)
    assertNotNull(m3)

    val text4 = "> multiple\n> lines\n> of quote\nactual text"
    val m4 = quoteLines.find(text4)
    assertNotNull(m4)

    val text5 = "> "
    val m5 = quoteLines.find(text5)
    assertNotNull(m5)

    val text6 = "> " + "a".repeat(100)
    val start = System.currentTimeMillis()
    val m6 = quoteLines.find(text6)
    val elapsed = System.currentTimeMillis() - start
    println("Elapsed: $elapsed ms")
    assertTrue("Regex must complete quickly", elapsed < 1000)
  }
}
