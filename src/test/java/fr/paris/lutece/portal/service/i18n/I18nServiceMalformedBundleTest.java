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
package fr.paris.lutece.portal.service.i18n;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.util.ErrorLogCapture;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * LUT-32074: a messages file that cannot be loaded (malformed unicode escape) is written in the error log, once, and the page keeps working with
 * the values of the parent bundle.
 */
public class I18nServiceMalformedBundleTest extends LuteceTestCase
{
    private static final String MALFORMED = "btnNew=Cr\\u00Xe9er\n";

    @AfterEach
    public void resetI18nCache( )
    {
        I18nService.resetCache( );
    }

    /**
     * The French file is malformed: the default (English) bundle answers and one error names the French file.
     */
    @Test
    public void testMalformedLocalizedBundleFallsBackToParent( ) throws Exception
    {
        String strPlugin = "lut32074parent";
        File dirBundle = createBundleDirectory( strPlugin );
        write( new File( dirBundle, strPlugin + "_messages.properties" ), "btnNew=Create\n" );
        write( new File( dirBundle, strPlugin + "_messages_fr.properties" ), MALFORMED );
        I18nService.resetCache( );

        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            Assertions.assertEquals( "Create", I18nService.getLocalizedString( strPlugin + ".btnNew", Locale.FRENCH ) );
            Assertions.assertEquals( "Create", I18nService.getLocalizedString( strPlugin + ".btnNew", Locale.FRENCH ) );
            Assertions.assertEquals( "Create", I18nService.getLocalizedString( strPlugin + ".btnNew", Locale.FRANCE ) );

            List<String> listErrors = errorsAbout( capture, strPlugin + "_messages_fr.properties" );
            Assertions.assertEquals( 1, listErrors.size( ), "Expected exactly one error naming the malformed file. Errors: " + capture.getErrors( ) );
            Assertions.assertTrue( listErrors.get( 0 ).contains( "Malformed" ), "The error must give the cause: " + listErrors.get( 0 ) );
        }
    }

    /**
     * The only messages file of the bundle is malformed: there is no parent, the page still does not fail (empty label, as for a missing key) and
     * one error names the file.
     */
    @Test
    public void testMalformedBundleWithoutParentDoesNotFail( ) throws Exception
    {
        String strPlugin = "lut32074noparent";
        File dirBundle = createBundleDirectory( strPlugin );
        write( new File( dirBundle, strPlugin + "_messages.properties" ), MALFORMED );
        I18nService.resetCache( );

        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            Assertions.assertEquals( "", I18nService.getLocalizedString( strPlugin + ".btnNew", Locale.FRENCH ) );
            Assertions.assertEquals( "", I18nService.getLocalizedString( strPlugin + ".btnNew", Locale.FRANCE ) );
            Assertions.assertDoesNotThrow( ( ) -> I18nService.localize( "<p>#i18n{" + strPlugin + ".btnNew}</p>", Locale.FRENCH ) );

            List<String> listErrors = errorsAbout( capture, strPlugin + "_messages.properties" );
            Assertions.assertEquals( 1, listErrors.size( ), "Expected exactly one error naming the malformed file. Errors: " + capture.getErrors( ) );
        }
    }

    private File createBundleDirectory( String strPlugin ) throws URISyntaxException
    {
        File dirClasses = new File( getClass( ).getClassLoader( ).getResource( "" ).toURI( ) );
        File dirBundle = new File( dirClasses, "fr/paris/lutece/plugins/" + strPlugin + "/resources" );
        dirBundle.mkdirs( );

        return dirBundle;
    }

    private static void write( File file, String strContent ) throws IOException
    {
        Files.write( file.toPath( ), strContent.getBytes( StandardCharsets.ISO_8859_1 ) );
    }

    private static List<String> errorsAbout( ErrorLogCapture capture, String strFileName )
    {
        return capture.getErrors( ).stream( ).filter( s -> s.contains( "could not be loaded" ) && s.contains( "/" + strFileName ) )
                .collect( Collectors.toList( ) );
    }
}
