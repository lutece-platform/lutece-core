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
package fr.paris.lutece.portal.service.message;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.content.PageData;
import fr.paris.lutece.portal.service.includes.PageInclude;
import fr.paris.lutece.portal.service.includes.PageIncludeService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import fr.paris.lutece.portal.web.constants.Markers;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * LUT-34545: the head of the front office message page (minimal_header.html) links no web manifest of its own, the root
 * site.webmanifest does not exist (404); a plugin provides the PWA head with pwa_head, as on page_frameset.html (LUT-35258)
 */
public class SiteMessagePageHeadTest extends LuteceTestCase
{
    private static final String TEMPLATE_PAGE_SITE_MESSAGE = "skin/site/page_site_message.html";
    private static final String PWA_HEAD = "<link rel=\"manifest\" href=\"plugins/bh/pwa.webmanifest\">";

    private String render( String strPwaHead )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        PageData data = new PageData( );
        data.setName( "Bh-message" );
        data.setContent( "<p>Bh-content</p>" );

        Map<String, Object> model = new HashMap<>( );
        for ( PageInclude pic : PageIncludeService.getIncludes( ) )
        {
            pic.fillTemplate( model, data, 0, request );
        }
        model.put( Markers.PAGE_NAME, data.getName( ) );
        model.put( Markers.PAGE_TITLE, data.getName( ) );
        model.put( Markers.PAGE_CONTENT, HtmlMarkup.of( data.getContent( ) ) );
        model.put( Markers.BASE_URL, "http://localhost/lutece/" );
        if ( strPwaHead != null )
        {
            model.put( "pwa_head", HtmlMarkup.of( strPwaHead ) );
        }

        return AppTemplateService.getTemplate( TEMPLATE_PAGE_SITE_MESSAGE, Locale.FRENCH, model ).getHtml( );
    }

    /**
     * Without PWA plugin, no manifest (the root site.webmanifest does not exist)
     */
    @Test
    public void testNoManifestWithoutPwaHead( )
    {
        String strHtml = render( null );

        assertTrue( strHtml.contains( "Bh-content" ), strHtml );
        assertFalse( strHtml.contains( "site.webmanifest" ), strHtml );
        assertFalse( strHtml.contains( "rel=\"manifest\"" ), strHtml );
    }

    /**
     * The PWA head given by a plugin is written in the head of the page
     */
    @Test
    public void testPwaHeadWrittenInTheHead( )
    {
        String strHtml = render( PWA_HEAD );

        int nPwa = strHtml.indexOf( PWA_HEAD );
        assertTrue( nPwa > 0, strHtml );
        assertTrue( nPwa < strHtml.indexOf( "</head>" ), strHtml );
        assertFalse( strHtml.contains( "site.webmanifest" ), strHtml );
    }
}
