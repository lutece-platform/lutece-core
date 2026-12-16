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
package fr.paris.lutece.portal.business.securityheader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.sql.DAOUtil;

/**
 * The warning changeset of the 8.1.0 upgrade (rev20): its precondition counts the active page Content-Security-Policy headers that lack
 * the hosts of the translation menu. Played on HSQLDB with the query read from the script.
 */
public class SecurityHeaderUpgradeScriptTest extends LuteceTestCase
{
    private static final Path SCRIPT = Path.of( "src/sql/upgrade/update_db_lutece_core-8.0.2-8.1.0.sql" );
    private static final String CHANGESET = "core:update_db_lutece_core-8.0.2-8.1.0-rev20.sql";
    // Default page policy of 8.1.0 (init_db_lutece_core.sql and rev10)
    private static final String CSP_810 = "default-src 'self' https://translate.googleapis.com ; script-src 'self' 'unsafe-inline' https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/; style-src 'self' 'unsafe-inline' https://www.gstatic.com; img-src 'self' data: blob: https://translate.google.com/ https://translate.googleapis.com https://translate-pa.googleapis.com https://www.gstatic.com https://fonts.gstatic.com https://www.google.com ; connect-src 'self' blob: https://translate-pa.googleapis.com https://translate.googleapis.com https://translate.google.com/; object-src 'none'; font-src 'self' data:;form-action 'self'; frame-ancestors 'self'; upgrade-insecure-requests";
    // Default page policy of 8.0.0 and 8.0.1 changed by an administrator: rev10 keeps it
    private static final String CSP_MODIFIED = "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob: https://tile.openstreetmap.org; connect-src 'self' blob:; object-src 'none'; font-src 'self' data:;form-action 'self'; frame-ancestors 'self'; upgrade-insecure-requests";

    /**
     * Returns the lines of the changeset
     */
    private static List<String> changeset( ) throws IOException
    {
        List<String> lines = Files.readAllLines( SCRIPT, StandardCharsets.UTF_8 );
        int nStart = -1;
        for ( int i = 0; i < lines.size( ); i++ )
        {
            if ( lines.get( i ).startsWith( "-- changeset " + CHANGESET ) )
            {
                nStart = i;
            }
            else if ( nStart >= 0 && lines.get( i ).startsWith( "-- changeset " ) )
            {
                return lines.subList( nStart, i );
            }
        }
        assertTrue( nStart >= 0, "changeset " + CHANGESET + " in " + SCRIPT );
        return lines.subList( nStart, lines.size( ) );
    }

    private static String precondition( List<String> changeset )
    {
        Pattern pattern = Pattern.compile( "^-- precondition-sql-check expectedResult:0 (.+)$" );
        for ( String line : changeset )
        {
            Matcher matcher = pattern.matcher( line );
            if ( matcher.matches( ) )
            {
                return matcher.group( 1 );
            }
        }
        fail( "no precondition-sql-check expectedResult:0 in " + CHANGESET );
        return null;
    }

    private static int count( String strSql )
    {
        try ( DAOUtil daoUtil = new DAOUtil( strSql ) )
        {
            daoUtil.executeQuery( );
            assertTrue( daoUtil.next( ) );
            return daoUtil.getInt( 1 );
        }
    }

    private static SecurityHeader create( String strName, String strValue, String strType, boolean bActive )
    {
        SecurityHeader header = new SecurityHeader( );
        header.setName( strName );
        header.setValue( strValue );
        header.setDescription( "junit LUT rev20" );
        header.setType( strType );
        header.setPageCategory( SecurityHeaderType.PAGE.getCode( ).equals( strType ) ? SecurityHeaderPageCategory.ALL.getCode( ) : null );
        SecurityHeaderHome.create( header );
        SecurityHeaderHome.updateIsActive( header.getId( ), bActive );
        return header;
    }

    /**
     * The changeset warns (onFail:WARN) and changes nothing; its precondition counts a modified policy and not the 8.1.0 default.
     */
    @Test
    public void testWarningOnModifiedPolicyOnly( ) throws IOException
    {
        List<String> lines = changeset( );
        assertTrue( lines.stream( ).anyMatch( line -> line.startsWith( "-- preconditions onFail:WARN" ) ), "onFail:WARN" );
        assertTrue( lines.stream( ).anyMatch( line -> line.equals( "UPDATE core_datastore SET entity_value = entity_value WHERE 1 = 0;" ) ),
                "a body that changes nothing" );
        String strSql = precondition( lines );

        int nBefore = count( strSql );
        SecurityHeader header = create( "Content-Security-Policy", CSP_810, SecurityHeaderType.PAGE.getCode( ), true );
        SecurityHeader restHeader = create( "Content-Security-Policy", "frame-ancestors 'none'", SecurityHeaderType.REST_API.getCode( ), true );
        SecurityHeader inactive = create( "Content-Security-Policy", CSP_MODIFIED, SecurityHeaderType.PAGE.getCode( ), false );
        SecurityHeader other = create( "X-Frame-Options", "DENY", SecurityHeaderType.PAGE.getCode( ), true );
        try
        {
            assertEquals( nBefore, count( strSql ), "8.1.0 default policy, REST policy, inactive policy, other header: no warning" );

            header.setValue( CSP_MODIFIED );
            SecurityHeaderHome.update( header );
            assertEquals( nBefore + 1, count( strSql ), "modified policy without the translation hosts: warning" );

            header.setValue( CSP_810.replace( " https://www.google.com", "" ) );
            SecurityHeaderHome.update( header );
            assertEquals( nBefore + 1, count( strSql ), "one host missing: warning" );

            header.setValue( CSP_MODIFIED.replace( "img-src 'self'", "img-src 'self' https://translate.google.com/ https://translate.googleapis.com https://translate-pa.googleapis.com https://www.gstatic.com https://fonts.gstatic.com https://www.google.com" ) );
            SecurityHeaderHome.update( header );
            assertEquals( nBefore, count( strSql ), "modified policy completed with the hosts by the administrator: no warning" );
        }
        finally
        {
            for ( SecurityHeader created : new SecurityHeader [ ] { header, restHeader, inactive, other } )
            {
                SecurityHeaderHome.remove( created.getId( ) );
            }
        }
    }

    /**
     * The policy created by the install script holds every host: a new site gets no warning.
     */
    @Test
    public void testInstallScriptPolicyHasTheHosts( ) throws IOException
    {
        String strInit = Files.readString( Path.of( "src/sql/init_db_lutece_core.sql" ), StandardCharsets.UTF_8 );
        assertTrue( strInit.contains( CSP_810.replace( "'", "''" ) ), "the 8.1.0 default policy of the test is the one of the install script" );
    }
}
