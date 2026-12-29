/*
 * Copyright (c) 2002-2026, City of Paris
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
package fr.paris.lutece.portal.service.csv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.opencsv.CSVReader;

import fr.paris.lutece.portal.business.physicalfile.PhysicalFile;
import fr.paris.lutece.portal.business.physicalfile.PhysicalFileHome;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * Tests of {@link CSVReaderService#readCSVFile(PhysicalFile, int, boolean, boolean, boolean, Locale, String)}
 */
public class CSVReaderServiceTest extends LuteceTestCase
{
    private static final byte [ ] CSV_CONTENT = "a;b\nc;d\n".getBytes( StandardCharsets.UTF_8 );

    private static class RecordingCSVReaderService extends CSVReaderService
    {
        private final List<String> _listReadLines = new ArrayList<>( );

        @Override
        protected List<CSVMessageDescriptor> readLineOfCSVFile( String [ ] strLineDataArray, int nLineNumber, Locale locale, String strBaseUrl )
        {
            _listReadLines.add( String.join( ",", strLineDataArray ) );
            return new ArrayList<>( );
        }

        @Override
        protected List<CSVMessageDescriptor> checkLineOfCSVFile( String [ ] strLineDataArray, int nLineNumber, Locale locale )
        {
            return new ArrayList<>( );
        }

        @Override
        protected List<CSVMessageDescriptor> getEndOfProcessMessages( int nNbLineParses, int nNbLinesWithoutErrors, Locale locale )
        {
            return new ArrayList<>( );
        }
    }

    private List<CSVMessageDescriptor> read( RecordingCSVReaderService service, PhysicalFile physicalFile )
    {
        return service.readCSVFile( physicalFile, 2, false, false, false, Locale.FRENCH, "" );
    }

    private void assertNoFileFound( List<CSVMessageDescriptor> listMessages )
    {
        assertEquals( 1, listMessages.size( ) );
        assertEquals( CSVMessageLevel.ERROR, listMessages.get( 0 ).getMessageLevel( ) );
    }

    @Test
    void testReadNullPhysicalFile( )
    {
        RecordingCSVReaderService service = new RecordingCSVReaderService( );

        assertNoFileFound( read( service, null ) );
        assertTrue( service._listReadLines.isEmpty( ) );
    }

    @Test
    void testReadPhysicalFileWithContent( )
    {
        RecordingCSVReaderService service = new RecordingCSVReaderService( );
        PhysicalFile physicalFile = new PhysicalFile( );
        physicalFile.setValue( CSV_CONTENT );

        assertTrue( read( service, physicalFile ).isEmpty( ) );
        assertEquals( List.of( "a,b", "c,d" ), service._listReadLines );
    }

    @Test
    void testReadPhysicalFileLoadedFromDatabase( )
    {
        PhysicalFile storedFile = new PhysicalFile( );
        storedFile.setValue( CSV_CONTENT );
        int nId = PhysicalFileHome.create( storedFile );

        try
        {
            RecordingCSVReaderService service = new RecordingCSVReaderService( );
            PhysicalFile physicalFile = new PhysicalFile( );
            physicalFile.setIdPhysicalFile( nId );

            assertTrue( read( service, physicalFile ).isEmpty( ) );
            assertEquals( List.of( "a,b", "c,d" ), service._listReadLines );
        }
        finally
        {
            PhysicalFileHome.remove( nId );
        }
    }

    @Test
    void testReadUnknownPhysicalFile( )
    {
        RecordingCSVReaderService service = new RecordingCSVReaderService( );
        PhysicalFile physicalFile = new PhysicalFile( );
        physicalFile.setIdPhysicalFile( -1 );

        assertNoFileFound( read( service, physicalFile ) );
        assertTrue( service._listReadLines.isEmpty( ) );
    }

    /**
     * A reader that gives lines, then fails
     */
    private static class FailingCSVReader extends CSVReader
    {
        private final List<String [ ]> _listLines;
        private final int _nFailures;
        private int _nCalls;

        /**
         * @param listLines
         *            the lines given before and after the failures
         * @param nFailedCall
         *            the number of the first call that fails, from 0
         * @param nFailures
         *            the number of calls that fail
         */
        FailingCSVReader( List<String [ ]> listLines, int nFailedCall, int nFailures )
        {
            super( Reader.nullReader( ) );
            _listLines = new ArrayList<>( listLines );
            _nCalls = -nFailedCall;
            _nFailures = nFailures;
        }

        @Override
        public String [ ] readNext( ) throws IOException
        {
            int nCall = _nCalls++;

            if ( nCall >= 0 && nCall < _nFailures )
            {
                throw new IOException( "expected by the test" );
            }

            return _listLines.isEmpty( ) ? null : _listLines.remove( 0 );
        }
    }

    private static List<String [ ]> lines( )
    {
        return List.of( new String [ ] { "a", "b" }, new String [ ] { "c", "d" }, new String [ ] { "e", "f" } );
    }

    private List<CSVMessageDescriptor> read( RecordingCSVReaderService service, CSVReader csvReader, boolean bCheckFirst, boolean bExitOnError, boolean bSkipFirstLine )
    {
        return service.readCSVFile( Reader.nullReader( ), csvReader, 2, bCheckFirst, bExitOnError, bSkipFirstLine, Locale.FRENCH, "" );
    }

    private void assertUnreadableLine( int nLine, List<CSVMessageDescriptor> listMessages )
    {
        assertEquals( 1, listMessages.size( ) );
        assertEquals( CSVMessageLevel.ERROR, listMessages.get( 0 ).getMessageLevel( ) );
        assertEquals( nLine, listMessages.get( 0 ).getLineNumber( ) );
    }

    /**
     * A line that cannot be read ends the reading: the previous line is not processed twice, with or without the check of the whole file
     */
    @Test
    @Timeout( 30 )
    void testLineThatCannotBeRead( )
    {
        for ( boolean bCheckFirst : new boolean [ ] { true, false } )
        {
            for ( int nFailures : new int [ ] { 1, Integer.MAX_VALUE } )
            {
                RecordingCSVReaderService service = new RecordingCSVReaderService( );

                assertUnreadableLine( 3, read( service, new FailingCSVReader( lines( ), 2, nFailures ), bCheckFirst, false, false ) );
                assertEquals( List.of( "a,b", "c,d" ), service._listReadLines );
            }
        }
    }

    /**
     * The message gives the number of the line in the file, with its header, and tells that the next lines are not processed, whether the file is checked first
     * or not
     */
    @Test
    void testMessageOfTheEndOfTheReading( )
    {
        for ( boolean bCheckFirst : new boolean [ ] { true, false } )
        {
            List<CSVMessageDescriptor> listMessages = read( new RecordingCSVReaderService( ), new FailingCSVReader( lines( ), 2, 1 ), bCheckFirst, false, true );
            assertUnreadableLine( 3, listMessages );
            assertEquals( "Lecture arr\u00eat\u00e9e \u00e0 la ligne 3 : cette ligne et les suivantes ne sont pas trait\u00e9es.",
                    listMessages.get( 0 ).getMessageContent( ) );
        }
    }

    /**
     * No line can be read: one message for the header, one for the first line
     */
    @Test
    @Timeout( 30 )
    void testNoLineCanBeRead( )
    {
        RecordingCSVReaderService service = new RecordingCSVReaderService( );

        assertEquals( 2, read( service, new FailingCSVReader( lines( ), 0, Integer.MAX_VALUE ), true, false, true ).size( ) );
        assertTrue( service._listReadLines.isEmpty( ) );
    }

    /**
     * With the end on the first error, nothing is processed when the check of the whole file finds a line that cannot be read
     */
    @Test
    void testLineThatCannotBeReadWithExitOnError( )
    {
        RecordingCSVReaderService service = new RecordingCSVReaderService( );

        assertUnreadableLine( 3, read( service, new FailingCSVReader( lines( ), 2, 1 ), true, true, false ) );
        assertTrue( service._listReadLines.isEmpty( ) );
    }

    /**
     * A real file whose last line has a quote that is never closed
     */
    @Test
    @Timeout( 30 )
    void testQuoteNeverClosed( )
    {
        RecordingCSVReaderService service = new RecordingCSVReaderService( );
        CSVReader csvReader = new CSVReader( new StringReader( "a,b\nc,d\ne,\"f\n" ) );

        assertUnreadableLine( 3, read( service, csvReader, true, false, false ) );
        assertEquals( List.of( "a,b", "c,d" ), service._listReadLines );
    }

    /**
     * The errors of the check of the whole file are given in the order of the lines, with the line that cannot be read
     */
    @Test
    void testErrorsOfTheCheckAreSorted( )
    {
        RecordingCSVReaderService service = new RecordingCSVReaderService( );
        List<String [ ]> listLines = List.of( new String [ ] { "a", "b" }, new String [ ] { "c" }, new String [ ] { "e", "f" } );

        List<CSVMessageDescriptor> listMessages = read( service, new FailingCSVReader( listLines, 3, 1 ), true, false, false );

        assertEquals( List.of( 2, 4 ), listMessages.stream( ).map( CSVMessageDescriptor::getLineNumber ).toList( ) );
        assertTrue( service._listReadLines.isEmpty( ) );
    }
}
