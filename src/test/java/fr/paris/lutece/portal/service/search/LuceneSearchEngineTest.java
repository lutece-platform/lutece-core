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
package fr.paris.lutece.portal.service.search;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.FieldType;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.IndexWriterConfig.OpenMode;
import org.apache.lucene.store.Directory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.service.daemon.AppDaemonService;
import fr.paris.lutece.portal.service.daemon.DaemonEntry;
import fr.paris.lutece.portal.service.init.LuteceInitException;
import fr.paris.lutece.portal.service.security.LuteceUser;
import fr.paris.lutece.portal.service.security.MokeLuteceAuthentication;
import fr.paris.lutece.portal.service.security.SecurityService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * Test the LuceneSearchEngine class
 */
public class LuceneSearchEngineTest extends LuteceTestCase
{
    private static final String INDEXER_DAEMON_ID = "indexer";
    private static final long INDEXER_DAEMON_WAIT_MILLIS = 60000L;
    private static Boolean _bIndexerDaemonInitialState;
    private @Inject SearchEngine _engine;

    /* mimic initialization in IndexationService.processIndexing */
    private IndexWriter getIndexWriter( Directory dir ) throws Exception
    {
        IndexWriterConfig conf = new IndexWriterConfig( IndexationService.getAnalyser( ) );
        conf.setOpenMode( OpenMode.CREATE );
        return new IndexWriter( dir, conf );
    }

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        // The indexer daemon of the test JVM (started by AppInit, or again by other tests) rebuilds the same index
        // with IndexationService.processIndexing: it must neither hold the write lock nor wipe the test documents
        stopIndexerDaemon( );

        FieldType ft = new FieldType( StringField.TYPE_STORED );
        ft.setOmitNorms( false );
        Document doc = new Document( );
        doc.add( new Field( SearchItem.FIELD_DATE, "2014-06-06", ft ) );
        doc.add( new Field( SearchItem.FIELD_CONTENTS, "lutecefoo lutecebar", TextField.TYPE_NOT_STORED ) );
        doc.add( new StringField( SearchItem.FIELD_METADATA, "lutecetag", Field.Store.NO ) );

        doc.add( new Field( SearchItem.FIELD_TYPE, "lutecetype", ft ) );
        doc.add( new Field( SearchItem.FIELD_ROLE, "role1", ft ) );

        Document doc2 = new Document( );
        doc2.add( new Field( SearchItem.FIELD_CONTENTS, "lutecebaz", TextField.TYPE_NOT_STORED ) );
        doc2.add( new Field( SearchItem.FIELD_ROLE, Page.ROLE_NONE, ft ) );

        // Not using IndexationService.write(doc) because it needs to be
        // called by IndexationService.processIndexing() (or else it throws null pointer exception).
        // processIndexing is static synchronized: holding the class lock keeps any other indexing out while the
        // index of the test is written. The index is written before each test, so that one failure cannot empty it
        // for the next tests.
        synchronized( IndexationService.class )
        {
            try ( Directory dir = IndexationService.getDirectoryIndex( ); IndexWriter indexWriter = getIndexWriter( dir ) )
            {
                indexWriter.addDocument( doc );
                indexWriter.addDocument( doc2 );
            }
        }
    }

    /**
     * Restarts the indexer daemon if it was running before the tests of this class
     */
    @AfterAll
    protected static void restoreIndexerDaemon( )
    {
        if ( Boolean.TRUE.equals( _bIndexerDaemonInitialState ) )
        {
            AppDaemonService.startDaemon( INDEXER_DAEMON_ID );
        }
        _bIndexerDaemonInitialState = null;
    }

    /**
     * Stops the indexer daemon and waits for the end of a run in progress
     *
     * @throws InterruptedException
     *             if interrupted while waiting
     */
    private static void stopIndexerDaemon( ) throws InterruptedException
    {
        DaemonEntry entry = AppDaemonService.getDaemonEntry( INDEXER_DAEMON_ID );

        if ( entry == null )
        {
            return;
        }

        if ( _bIndexerDaemonInitialState == null )
        {
            _bIndexerDaemonInitialState = entry.isRunning( );
        }

        if ( entry.isRunning( ) )
        {
            AppDaemonService.stopDaemon( INDEXER_DAEMON_ID );
        }

        long lDeadline = System.currentTimeMillis( ) + INDEXER_DAEMON_WAIT_MILLIS;

        while ( entry.isInProgress( ) && System.currentTimeMillis( ) < lDeadline )
        {
            Thread.sleep( 50 );
        }
        assertFalse( "The indexer daemon is still running after " + INDEXER_DAEMON_WAIT_MILLIS + " ms", entry.isInProgress( ) );
    }

    @Test
    public void testSearchSimpleMatch( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        List<SearchResult> listResults = _engine.getSearchResults( "lutecefoo", request );
        assertTrue( "The search results list should have one element. Got : " + listResults, listResults != null && listResults.size( ) == 1 );
    }

    @Test
    public void testSearchSimpleNoMatch( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        List<SearchResult> listResults = _engine.getSearchResults( "lutecebadfoo", request );
        assertTrue( "The search results list should have no elements. Got : " + listResults, listResults != null && listResults.size( ) == 0 );
    }

    @Test
    public void testSearchDateMatch( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "date_after", "01/01/2014" );
        request.setParameter( "date_before", "01/10/2015" );
        List<SearchResult> listResults = _engine.getSearchResults( "lutecefoo", request );
        assertTrue( "The search results list should have one element. Got : " + listResults, listResults != null && listResults.size( ) == 1 );
    }

    @Test
    public void testSearchDateNoMatch( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "date_after", "01/01/2010" );
        request.setParameter( "date_before", "01/10/2011" );
        List<SearchResult> listResults = _engine.getSearchResults( "lutecefoo", request );
        assertTrue( "The search results list should have no elements. Got : " + listResults, listResults != null && listResults.size( ) == 0 );
    }

    @Test
    public void testSearchTypeMatch( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "type_filter", "lutecetype" );
        List<SearchResult> listResults = _engine.getSearchResults( "lutecefoo", request );
        assertTrue( "The search results list should have one element. Got : " + listResults, listResults != null && listResults.size( ) == 1 );
    }

    @Test
    public void testSearchTypeNoMatch( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "type_filter", "lutecebadtype" );
        List<SearchResult> listResults = _engine.getSearchResults( "lutecefoo", request );
        assertTrue( "The search results list should have no elements. Got : " + listResults, listResults != null && listResults.size( ) == 0 );
    }

    @Test
    public void testSearchTagMatch( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "tag_filter", "lutecetag" );
        List<SearchResult> listResults = _engine.getSearchResults( "lutecetag", request );
        assertTrue( "The search results list should have one element. Got : " + listResults, listResults != null && listResults.size( ) == 1 );
    }

    @Test
    public void testSearchTagNoMatch( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "tag_filter", "lutecetag" );
        List<SearchResult> listResults = _engine.getSearchResults( "lutecebadtag", request );
        assertTrue( "The search results list should have no elements. Got : " + listResults, listResults != null && listResults.size( ) == 0 );
    }

    @Test
    public void testSearchUserMatch( ) throws Exception
    {
        boolean authStatus = enableAuthentication( );
        try
        {
            LuteceUser user = new LuteceUser( "junit", SecurityService.getInstance( ).getAuthenticationService( ) )
            {
            };

            user.setRoles( Arrays.asList( "role1" ) );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.getSession( ).setAttribute( "lutece_user", user );

            List<SearchResult> listResults = _engine.getSearchResults( "lutecefoo", request );
            assertTrue( "The search results list should have one element. Got : " + listResults, listResults != null && listResults.size( ) == 1 );
        }
        finally
        {
            restoreAuthentication( authStatus );
        }
    }

    @Test
    public void testSearchUserNoMatch( ) throws Exception
    {
        boolean authStatus = enableAuthentication( );
        try
        {
            LuteceUser user = new LuteceUser( "junit", SecurityService.getInstance( ).getAuthenticationService( ) )
            {
            };

            user.setRoles( Arrays.asList( "role2" ) );
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.getSession( ).setAttribute( "lutece_user", user );

            List<SearchResult> listResults = _engine.getSearchResults( "lutecefoo", request );
            assertTrue( "The search results list should have no elements. Got : " + listResults, listResults != null && listResults.size( ) == 0 );
        }
        finally
        {
            restoreAuthentication( authStatus );
        }
    }

    @Test
    public void testSearchUserNoMatchNoUser( ) throws Exception
    {
        boolean authStatus = enableAuthentication( );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );

            List<SearchResult> listResults = _engine.getSearchResults( "lutecebadfoo", request );
            assertTrue( "The search results list should have no elements. Got : " + listResults, listResults != null && listResults.size( ) == 0 );
        }
        finally
        {
            restoreAuthentication( authStatus );
        }
    }

    private void restoreAuthentication( boolean status ) throws IOException, LuteceInitException
    {
        if ( !status )
        {
            System.getProperties( ).remove( "mylutece.authentication.enable");
            System.getProperties( ).remove( "mylutece.authentication.class" );
            SecurityService.init( );
        }
    }

    private boolean enableAuthentication( ) throws IOException, LuteceInitException
    {
        boolean status = SecurityService.isAuthenticationEnable( );
        if ( !status )
        {
            System.setProperty( "mylutece.authentication.enable", "true" );
            System.setProperty( "mylutece.authentication.class", MokeLuteceAuthentication.class.getName( ) );
            SecurityService.init( );
        }
        return status;
    }

    /**
     * A query that is not valid in the Lucene syntax is searched as plain words
     */
    @Test
    public void testSearchInvalidSyntax( ) throws Exception
    {
        for ( String strQuery : new String [ ] {
                "lutecefoo ?", "lutecefoo AND", "lutecefoo (", "lutecefoo OR", "\"lutecefoo", "lutecefoo ]"
        } )
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            List<SearchResult> listResults = _engine.getSearchResults( strQuery, request );
            assertTrue( listResults.size( ) >= 1, "results expected for " + strQuery );
        }
    }

    /**
     * The Lucene syntax still works
     */
    @Test
    public void testSearchValidSyntax( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        assertTrue( _engine.getSearchResults( "lutecefoo AND lutecebadfoo", request ).isEmpty( ) );
        assertTrue( _engine.getSearchResults( "lutecefoo OR lutecebadfoo", request ).size( ) >= 1 );
    }

    /**
     * A document indexed without date (e.g. the HTML pages of plugin-htmlpage) is returned without date, and no « Bad Date
     * Format » error is logged for it at each search.
     */
    @Test
    public void testResultWithoutDateLogsNoError( ) throws Exception
    {
        try ( fr.paris.lutece.portal.service.util.ErrorLogCapture capture = new fr.paris.lutece.portal.service.util.ErrorLogCapture( ) )
        {
            List<SearchResult> listResults = _engine.getSearchResults( "lutecebaz", new MockHttpServletRequest( ) );
            assertTrue( "The search results list should have one element. Got : " + listResults, listResults != null && listResults.size( ) == 1 );
            assertTrue( "errors logged: " + capture.getErrors( ), capture.getErrors( ).isEmpty( ) );
        }
    }

    /**
     * A regular expression typed in the search box (/.../) is searched as plain words, not run as a RegexpQuery
     */
    @Test
    public void testRegularExpressionNotRun( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        assertEquals( 1, _engine.getSearchResults( "lutecebaz", request ).size( ), "plain word" );
        assertEquals( 0, _engine.getSearchResults( "/lutece.*/", request ).size( ), "regular expression searched as words" );
    }

    /**
     * The number of documents loaded for a search is bounded (lutece.search.maxResults, default 1000)
     */
    @Test
    public void testResultsBounded( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        assertEquals( 2, _engine.getSearchResults( "lutecefoo lutecebaz", request ).size( ), "both documents" );
        System.setProperty( "lutece.search.maxResults", "1" );
        try
        {
            assertEquals( 1, _engine.getSearchResults( "lutecefoo lutecebaz", request ).size( ), "bounded to 1" );
        }
        finally
        {
            System.clearProperty( "lutece.search.maxResults" );
        }
    }
}
