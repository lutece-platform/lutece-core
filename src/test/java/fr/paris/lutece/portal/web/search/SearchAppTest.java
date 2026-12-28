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
package fr.paris.lutece.portal.web.search;

import java.lang.reflect.Field;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.search.SearchParameterHome;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.search.ISponsoredLinksService;
import fr.paris.lutece.portal.service.search.SearchEngine;
import fr.paris.lutece.portal.service.search.SearchEngineException;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.ReferenceItem;
import jakarta.enterprise.inject.literal.NamedLiteral;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.inject.Inject;

/**
 * SearchApp Test Class
 *
 */
public class SearchAppTest extends LuteceTestCase
{
    private @Inject SearchApp instance;

    /**
     * Test of getPage method, of class fr.paris.lutece.portal.web.search.SearchApp.
     * 
     * @throws SiteMessageException
     */
    @Test
    public void testGetPage( ) throws SiteMessageException
    {
        System.out.println( "getPage" );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "query", "lutece" );
        request.addParameter( "items_per_page", "5" );

        int nMode = 0;
        Plugin plugin = null;

        assertNotNull( instance.getPage( request, nMode, plugin ) );
    }

    /**
     * A number of results per page that is not a number gives the default one
     */
    @Test
    public void testGetPageInvalidItemsPerPage( ) throws SiteMessageException
    {
        for ( String strItemsPerPage : new String [ ] {
                "abc", "-1", "0"
        } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.addParameter( "query", "lutece" );
            request.addParameter( "items_per_page", strItemsPerPage );

            assertNotNull( instance.getPage( request, 0, null ) );
        }
    }

    /**
     * A query with double quotes (a phrase of the Lucene syntax, or an unclosed quote) is searched, not refused as invalid; the other
     * characters refused in the inputs still refuse the query
     */
    @Test
    public void testGetPageQueryWithDoubleQuotes( ) throws SiteMessageException
    {
        for ( String strQuery : new String [ ] {
                "\"lutece portal\"", "\"lutece"
        } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.addParameter( "query", strQuery );
            String strContent = instance.getPage( request, 0, null ).getContent( );
            assertFalse( strContent.contains( "Invalid search term" ) || strContent.contains( "Terme(s) de recherche invalide(s)" ), strQuery );
        }

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "query", "<b>lutece" );
        String strContent = instance.getPage( request, 0, null ).getContent( );
        assertTrue( strContent.contains( "Invalid search term" ) || strContent.contains( "Terme(s) de recherche invalide(s)" ) );
    }

    /**
     * An engine that is unavailable is told to the visitor: an empty list would mean that nothing matches
     */
    @Test
    public void testGetPageTellsThatTheEngineIsUnavailable( ) throws Exception
    {
        assertEquals( "portal.search.message.searchUnavailable", getErrorOfThePage( false ) );
        assertEquals( "portal.search.message.invalidSearchTerms", getErrorOfThePage( true ) );
    }

    private static String getErrorOfThePage( boolean bQueryRefused ) throws Exception
    {
        SearchEngine engine = ( strQuery, request ) -> {
            throw new SearchEngineException( "junit", null, bQueryRefused );
        };
        SearchApp app = new SearchApp( );
        setField( app, "_engine", engine );
        setField( app, "_sponsoredLinksService",
                CDI.current( ).select( ISponsoredLinksService.class, NamedLiteral.of( "sponsoredlinks.sponsoredLinksService" ) ) );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "query", "junitsearch" );
        String strContent = app.getPage( request, 0, null ).getContent( );
        assertFalse( strContent.contains( I18nService.getLocalizedString( "portal.search.search_results.labelNoResultFor", request.getLocale( ) ) ) );

        for ( String strKey : new String [ ] {
                "portal.search.message.searchUnavailable", "portal.search.message.invalidSearchTerms"
        } )
        {
            if ( strContent.contains( I18nService.getLocalizedString( strKey, request.getLocale( ) ) ) )
            {
                return strKey;
            }
        }

        return null;
    }

    private static void setField( SearchApp app, String strName, Object value ) throws ReflectiveOperationException
    {
        Field field = SearchApp.class.getDeclaredField( strName );
        field.setAccessible( true );
        field.set( app, value );
    }

    /**
     * The operator and the type filters written back in the page never carry a marker resolved after the rendering
     */
    @Test
    public void testOperatorAndTypesDoNotCarryMarkers( ) throws SiteMessageException
    {
        String strKey = "portal.site.site_property.junit_search_marker";
        fr.paris.lutece.portal.service.datastore.DatastoreService.setDataValue( strKey, "junitresolvedvalue" );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.addParameter( "query", "lutece" );
            request.addParameter( "default_operator", "#dskey{" + strKey + "}" );
            request.addParameter( "type_filter", "#dskey{" + strKey + "}" );
            String strContent = instance.getPage( request, 0, null ).getContent( );
            assertFalse( strContent.contains( "junitresolvedvalue" ), "marker not resolved" );

            MockHttpServletRequest valid = new MockHttpServletRequest( );
            valid.addParameter( "query", "lutece" );
            valid.addParameter( "default_operator", "and" );
            assertNotNull( instance.getPage( valid, 0, null ).getContent( ) );
        }
        finally
        {
            fr.paris.lutece.portal.service.datastore.DatastoreService.removeData( strKey );
        }
    }

    /**
     * The date pickers of the date filter post the date in the format the server parses (not the ISO default of the picker)
     */
    @Test
    public void testDateFilterPostsTheServerFormat( ) throws SiteMessageException
    {
        ReferenceItem dateFilter = SearchParameterHome.findByKey( "date_filter" );
        String strSaved = dateFilter.getName( );

        try
        {
            dateFilter.setName( "1" );
            SearchParameterHome.update( dateFilter );

            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.addParameter( "query", "lutece" );
            request.addParameter( "date_after", "01/01/2020" );

            String strContent = instance.getPage( request, 0, null ).getContent( );

            assertTrue( strContent.contains( "name=\"date_after\"" ), "the date filter should be shown" );
            assertFalse( strContent.contains( "let dataFormat='yyyy-m-d 00:00:00'" ), "the pickers should post the server format" );
        }
        finally
        {
            dateFilter.setName( strSaved );
            SearchParameterHome.update( dateFilter );
        }
    }
}
