/*
 * Copyright (c) 2002-2022, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.portal.service.datastore;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.datastore.DataEntity;
import fr.paris.lutece.portal.business.datastore.DataEntityHome;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * DatastoreService Test
 */
public class DatastoreServiceTest extends LuteceTestCase
{
    private static final String KEY1 = "key1";
    private static final String KEY2 = "key2";
    private static final String VALUE_DEFAULT = "default";
    private static final String VALUE1 = "value1";
    private static final String VALUE2 = "value2";
    @Test
    public void test( )
    {
        String strValue = DatastoreService.getDataValue( KEY1, VALUE_DEFAULT );
        assertEquals( strValue, VALUE_DEFAULT );
        DatastoreService.setDataValue( KEY1, VALUE1 );
        strValue = DatastoreService.getDataValue( KEY1, VALUE_DEFAULT );
        assertEquals( strValue, VALUE1 );
        DatastoreService.removeData( KEY1 );
    }

    /**
     * A key looked up while absent must still be seen once it is created, then once it is removed :
     * the absent state is cached, so every write has to drop it.
     */
    @Test
    public void testAbsentThenCreatedThenRemoved( )
    {
        assertEquals( VALUE_DEFAULT, DatastoreService.getDataValue( KEY2, VALUE_DEFAULT ) );
        assertFalse( DatastoreService.existsKey( KEY2 ) );

        DatastoreService.setDataValue( KEY2, VALUE2 );
        assertTrue( DatastoreService.existsKey( KEY2 ) );
        assertEquals( VALUE2, DatastoreService.getDataValue( KEY2, VALUE_DEFAULT ) );

        DatastoreService.removeData( KEY2 );
        assertFalse( DatastoreService.existsKey( KEY2 ) );
        assertEquals( VALUE_DEFAULT, DatastoreService.getDataValue( KEY2, VALUE_DEFAULT ) );
    }

    /**
     * A key stored through the home rather than through this service must still become visible,
     * even when it was looked up while missing beforehand : the home drops the cached marker.
     */
    @Test
    public void testCreatedThroughHomeAfterMiss( )
    {
        String strKey = "key4";
        assertEquals( VALUE_DEFAULT, DatastoreService.getDataValue( strKey, VALUE_DEFAULT ) );

        DataEntityHome.create( new DataEntity( strKey, VALUE1 ) );
        assertEquals( VALUE1, DatastoreService.getDataValue( strKey, VALUE_DEFAULT ) );

        DataEntityHome.update( new DataEntity( strKey, VALUE2 ) );
        assertEquals( VALUE2, DatastoreService.getDataValue( strKey, VALUE_DEFAULT ) );

        DataEntityHome.remove( strKey );
        assertEquals( VALUE_DEFAULT, DatastoreService.getDataValue( strKey, VALUE_DEFAULT ) );
    }

    /**
     * insertDataValueIfAbsent must expose the value it stored, even when the key was looked up and
     * cached as absent beforehand.
     */
    @Test
    public void testInsertIfAbsentAfterMiss( )
    {
        String strKey = "key3";
        assertEquals( VALUE_DEFAULT, DatastoreService.getDataValue( strKey, VALUE_DEFAULT ) );
        assertTrue( DatastoreService.insertDataValueIfAbsent( strKey, VALUE1 ) );
        assertEquals( VALUE1, DatastoreService.getDataValue( strKey, VALUE_DEFAULT ) );
        assertFalse( DatastoreService.insertDataValueIfAbsent( strKey, VALUE2 ) );
        assertEquals( VALUE1, DatastoreService.getDataValue( strKey, VALUE_DEFAULT ) );
        DatastoreService.removeData( strKey );
    }

    /**
     * setDataValue called at the same time for a key that does not exist yet stores one of the values and never
     * fails on the primary key.
     *
     * @throws Exception
     *             if a write fails
     */
    @Test
    public void testConcurrentSetOfNewKey( ) throws Exception
    {
        int nThreads = 8;
        ExecutorService pool = Executors.newFixedThreadPool( nThreads );
        try
        {
            for ( int nRound = 0; nRound < 20; nRound++ )
            {
                String strKey = "junit.concurrent." + nRound;
                CyclicBarrier barrier = new CyclicBarrier( nThreads );
                List<Future<Object>> futures = new ArrayList<>( );
                for ( int nThread = 0; nThread < nThreads; nThread++ )
                {
                    futures.add( pool.submit( ( ) -> {
                        barrier.await( );
                        DatastoreService.setDataValue( strKey, VALUE1 );
                        return null;
                    } ) );
                }
                for ( Future<Object> future : futures )
                {
                    future.get( 10, TimeUnit.SECONDS );
                }
                assertEquals( VALUE1, DatastoreService.getDataValue( strKey, VALUE_DEFAULT ) );
                DatastoreService.removeData( strKey );
            }
        }
        finally
        {
            pool.shutdownNow( );
        }
    }

    /**
     * Templates read the site properties and the theme keys only; any other marker is left unresolved.
     */
    @Test
    public void testReplaceKeysTemplateKeysOnly( )
    {
        String strSiteKey = "test.site_property.replaceKeys";
        String strOtherKey = "test.replaceKeys.other";
        DatastoreService.setDataValue( strSiteKey, VALUE1 );
        DatastoreService.setDataValue( strOtherKey, VALUE2 );
        try
        {
            assertEquals( "a " + VALUE1 + " b", DatastoreService.replaceKeys( "a #dskey{" + strSiteKey + "} b" ) );
            assertEquals( "a #dskey{" + strOtherKey + "} b", DatastoreService.replaceKeys( "a #dskey{" + strOtherKey + "} b" ) );
        }
        finally
        {
            DatastoreService.removeData( strSiteKey );
            DatastoreService.removeData( strOtherKey );
        }
    }

    /**
     * A value containing the group reference and escape characters of a regular expression replacement is not interpreted.
     */
    @Test
    public void testReplaceKeysValueWrittenAsIs( )
    {
        String strKey = "test.site_property.replaceKeysQuoted";
        String strValue = "cost $1 \\ $";
        DatastoreService.setDataValue( strKey, strValue );
        try
        {
            // the replacement characters stay literal; the backslash is escaped (a marker may sit in a script string)
            assertEquals( "[cost $1 &#92; $]", DatastoreService.replaceKeys( "[#dskey{" + strKey + "}]" ) );
        }
        finally
        {
            DatastoreService.removeData( strKey );
        }
    }

    private static String replaced( String strKey, String strValue )
    {
        DatastoreService.setDataValue( strKey, strValue );
        try
        {
            return DatastoreService.replaceKeys( "#dskey{" + strKey + "}" );
        }
        finally
        {
            DatastoreService.removeData( strKey );
        }
    }

    /**
     * The values replaced after the rendering are escaped whatever the context: text, attribute, script string
     */
    @Test
    public void testReplaceKeysEscapesTheValues( )
    {
        String strKey = "test.site_property.replaceKeysEscaped";
        assertEquals( "&lt;b id=&quot;x&quot;&gt;l&#39;a&amp;b&lt;/b&gt;", replaced( strKey, "<b id=\"x\">l'a&b</b>" ) );
        assertEquals( "https://site/images/a.png,https://site/images/b.png", replaced( strKey, "https://site/images/a.png,https://site/images/b.png" ) );
        assertEquals( "data:image/png;base64,AAAA", replaced( strKey, "data:image/png;base64,AAAA" ) );
        assertEquals( "", replaced( strKey, "javascript:alert(1)" ), "script URL dropped" );
        assertEquals( "", replaced( strKey, " \tJaVaScRiPt :alert(1)" ), "script URL dropped, case and spaces ignored" );
        assertEquals( "", replaced( strKey, "data:text/html,<script>alert(1)</script>" ), "data URL other than an image dropped" );
    }

    /**
     * The blocks of HTML (.textblock, .htmlblock) keep their markup, sanitized
     */
    @Test
    public void testReplaceKeysSanitizesTheBlocks( )
    {
        for ( String strKey : new String [ ] { "test.site_property.popup.textblock", "test.site_property.popup.htmlblock" } )
        {
            String strHtml = replaced( strKey, "<p>Mentions <b>légales</b></p><script>alert(1)</script><img src=x onerror=alert(2)>" );
            assertTrue( strHtml.contains( "<b>légales</b>" ) || strHtml.contains( "<b>l&eacute;gales</b>" ), strHtml );
            assertFalse( strHtml.contains( "<script" ), strHtml );
            assertFalse( strHtml.contains( "onerror" ), strHtml );
        }
    }

    @Test
    public void testIsTemplateKey( )
    {
        assertTrue( DatastoreService.isTemplateKey( "portal.site.site_property.name" ) );
        assertTrue( DatastoreService.isTemplateKey( "portal.theme.site_property.banner.title" ) );
        assertTrue( DatastoreService.isTemplateKey( "sitelabels.site_property.mylabel" ) );
        assertTrue( DatastoreService.isTemplateKey( "theme.globalThemeCode" ) );
        assertTrue( DatastoreService.isTemplateKey( "mylutece.security.public_url.mylutece.url" ) );
        assertTrue( DatastoreService.isTemplateKey( "library.insert_service_media_type_image" ) );
        assertFalse( DatastoreService.isTemplateKey( "library.any" ) );
        assertFalse( DatastoreService.isTemplateKey( "core.advanced_parameters.any" ) );
        assertFalse( DatastoreService.isTemplateKey( "site_property" ) );
        assertFalse( DatastoreService.isTemplateKey( null ) );
    }
}
