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
package fr.paris.lutece.portal.service.template;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.datastore.DatastoreService;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * Rich text editor TinyMCE: configuration given by the optional template editor_tinymce_theme.html of a theme
 */
public class EditorTinymceThemeConfigTest extends LuteceTestCase
{
    private static final String KEY_CONFIG = "portal.theme.site_property.config.editor.textblock";
    private static final String CAPTURE_OF_THE_PROPERTY = "<#assign themeEditorConfig>${dskey('" + KEY_CONFIG + "')!}</#assign>";
    private static final String CONFIG = "menubar: 'edit', toolbar: \"a && b\"";

    private Path _pathTheme;
    private String _strConfig;

    @BeforeEach
    public void saveConfig( )
    {
        _pathTheme = Path.of( AppPathService.getAbsolutePathFromRelativePath( "/WEB-INF/templates/admin/util/editor/" ), "editor_tinymce_theme.html" );
        assertFalse( Files.exists( _pathTheme ), "the core has no theme file" );
        _strConfig = DatastoreService.getDataValue( KEY_CONFIG, "" );
    }

    @AfterEach
    public void restoreConfig( ) throws IOException
    {
        Files.deleteIfExists( _pathTheme );
        DatastoreService.setDataValue( KEY_CONFIG, _strConfig );
        AppTemplateService.resetCache( );
    }

    private String render( String strTheme, String strConfig ) throws IOException
    {
        if ( strTheme != null )
        {
            Files.writeString( _pathTheme, strTheme + "<#macro setEditorConfigOptionScript></#macro>", StandardCharsets.UTF_8 );
        }
        DatastoreService.setDataValue( KEY_CONFIG, strConfig );
        AppTemplateService.resetCache( );

        Map<String, Object> model = new HashMap<>( );
        model.put( "commonsGlobalThemeCode", "lutece" );

        return AppTemplateService.getTemplateFromStringFtl( "<#include \"/admin/util/editor/editor_tinymce6.html\" /><@initEditor />", Locale.FRENCH, model )
                .getHtml( );
    }

    private static void assertThemeConfig( String strExpected, String strHtml )
    {
        assertTrue( strHtml.contains( "const themeEditorConfig = {" + strExpected + "};" ), strHtml );
    }

    @Test
    public void testWithoutThemeFile( ) throws IOException
    {
        assertThemeConfig( "", render( null, CONFIG ) );
    }

    /**
     * site-theme-parisfr captures the site property: the quotes stay the ones entered
     */
    @Test
    public void testCaptureOfTheSiteProperty( ) throws IOException
    {
        assertThemeConfig( CONFIG, render( CAPTURE_OF_THE_PROPERTY, CONFIG ) );
    }

    @Test
    public void testCaptureOfAnEmptySiteProperty( ) throws IOException
    {
        assertThemeConfig( "", render( CAPTURE_OF_THE_PROPERTY, "" ) );
    }

    @Test
    public void testCaptureOfAConfigurationWrittenInTheTheme( ) throws IOException
    {
        assertThemeConfig( CONFIG, render( "<#assign themeEditorConfig>" + CONFIG + "</#assign>", "" ) );
    }

    @Test
    public void testExpressionOfTheTheme( ) throws IOException
    {
        assertThemeConfig( CONFIG, render( "<#assign themeEditorConfig = dskey('" + KEY_CONFIG + "') />", CONFIG ) );
    }

    @Test
    public void testThemeWithoutConfiguration( ) throws IOException
    {
        assertThemeConfig( "", render( "<#assign themeEditorExtraConfig>branding: 'x'</#assign>", CONFIG ) );
    }
}
