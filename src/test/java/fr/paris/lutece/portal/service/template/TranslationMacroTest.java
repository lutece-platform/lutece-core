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
package fr.paris.lutece.portal.service.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import freemarker.cache.FileTemplateLoader;
import freemarker.cache.MultiTemplateLoader;
import freemarker.cache.StringTemplateLoader;
import freemarker.cache.TemplateLoader;
import freemarker.core.HTMLOutputFormat;
import freemarker.template.Configuration;
import freemarker.template.TemplateException;
import freemarker.template.TemplateMethodModelEx;

/**
 * The translation menu of the front office sends the text of the pages to Google: it must not be used before the visitor chooses a language
 */
public class TranslationMacroTest
{
    private static final String TEMPLATES_ROOT = "webapp/WEB-INF/templates";
    private static final String PREFIX = "portal.theme.site_property.menu.translate.";
    private static final String GOOGLE_SCRIPT_TAG = "<script src=\"https://translate.google.com";
    private static final String BROWSER_LANGUAGE = "navigator.language";
    private static final String ALL_MACROS = "<@translationHead /><@translationMenu /><@translationInit />";

    private static String render( String strLangs, String strAuto ) throws IOException, TemplateException
    {
        Map<String, String> properties = new HashMap<>( );
        properties.put( PREFIX + "lang", "fr" );
        properties.put( PREFIX + "langs.textblock", strLangs );
        properties.put( PREFIX + "search.checkbox", "1" );
        if ( strAuto != null )
        {
            properties.put( PREFIX + "auto.checkbox", strAuto );
        }
        StringTemplateLoader snippets = new StringTemplateLoader( );
        snippets.putTemplate( "snippet.ftl", "<#include \"skin/themes/macros/components/javascript/translation.ftl\">" + ALL_MACROS );
        Configuration cfg = new Configuration( Configuration.VERSION_2_3_28 );
        cfg.setLocalizedLookup( false );
        cfg.setTemplateLoader( new MultiTemplateLoader( new TemplateLoader [ ] {
                new FileTemplateLoader( new File( TEMPLATES_ROOT ) ), snippets
        } ) );
        cfg.setOutputFormat( HTMLOutputFormat.INSTANCE );
        cfg.setAutoEscapingPolicy( Configuration.ENABLE_IF_DEFAULT_AUTO_ESCAPING_POLICY );
        cfg.setSharedVariable( "dskey", (TemplateMethodModelEx) args -> properties.getOrDefault( String.valueOf( args.get( 0 ) ), "DS Value Missing" ) );
        StringWriter out = new StringWriter( );
        cfg.getTemplate( "snippet.ftl" ).process( new HashMap<>( ), out );
        return out.toString( );
    }

    @Test
    public void testGoogleIsNotUsedBeforeAChoice( ) throws Exception
    {
        for ( String strAuto : new String [ ] {
                null, "0"
        } )
        {
            String strOutput = render( "en,zh-CN", strAuto );

            assertFalse( strOutput.contains( GOOGLE_SCRIPT_TAG ), strOutput );
            assertFalse( strOutput.contains( BROWSER_LANGUAGE ), strOutput );
        }
    }

    @Test
    public void testBrowserLanguageIsAnOption( ) throws Exception
    {
        String strOutput = render( "en,zh-CN", "1" );

        assertFalse( strOutput.contains( GOOGLE_SCRIPT_TAG ), strOutput );
        assertTrue( strOutput.contains( BROWSER_LANGUAGE ), strOutput );
    }

    @Test
    public void testMenuWarnsTheVisitor( ) throws Exception
    {
        String strOutput = render( "en,zh-CN", "0" );

        assertTrue( strOutput.contains( "#i18n{portal.theme.labelTranslateNotice}" ), strOutput );
        assertTrue( strOutput.indexOf( "labelTranslateNotice" ) < strOutput.indexOf( "data-lang=\"en\"" ), strOutput );
        assertTrue( strOutput.contains( "var allowed = ['en', 'zh-cn', 'fr'];" ), strOutput );
    }

    @Test
    public void testNoMenuWithoutOtherLanguage( ) throws Exception
    {
        assertEquals( "", render( "", "1" ).trim( ) );
    }
}
