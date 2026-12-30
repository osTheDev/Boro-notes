package com.boro.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Android lowercases the hosts in the network config and crashes the app when one is listed twice. */
class NetworkConfigTest {
    @Test
    fun everyHostIsListedOnce() {
        val file = File("src/main/res/xml/network_security_config.xml")
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("domain")
        val hosts = (0 until nodes.length).map { nodes.item(it).textContent.trim().lowercase() }
        assertTrue(hosts.isNotEmpty())
        assertEquals(hosts.distinct(), hosts)
    }
}
