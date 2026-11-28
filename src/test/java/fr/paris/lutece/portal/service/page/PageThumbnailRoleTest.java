/*
 * Copyright (c) 2002-2025, City of Paris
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
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNERS OR CONTRIBUTORS BE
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
package fr.paris.lutece.portal.service.page;

import java.security.SecureRandom;
import java.sql.Timestamp;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.business.style.PageTemplateHome;
import fr.paris.lutece.portal.service.portal.PortalService;
import fr.paris.lutece.portal.service.security.SecurityService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.inject.Inject;

/**
 * The thumbnail of a page reserved to a role is not sent to a visitor who does not hold the role
 */
public class PageThumbnailRoleTest extends LuteceTestCase
{
    @Inject
    private IPageService _pageService;

    @Test
    public void testThumbnailOfARestrictedPage( ) throws Exception
    {
        boolean bStatus = SecurityService.isAuthenticationEnable( );
        if ( !bStatus )
        {
            System.setProperty( "mylutece.authentication.enable", "true" );
            System.setProperty( "mylutece.authentication.class", PageExtendersVisibilityTest.RestrictedPageAuthentication.class.getName( ) );
            SecurityService.init( );
        }
        Page restricted = createPage( "junit_role_thumb" );
        Page open = createPage( Page.ROLE_NONE );
        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            LocalVariables.setLocal( null, request, new MockHttpServletResponse( ) );
            PageService service = (PageService) _pageService;
            assertNull( service.getImageResource( restricted.getId( ) ), "thumbnail of a restricted page refused to an anonymous visitor" );
            assertNotNull( service.getImageResource( open.getId( ) ), "thumbnail of a public page sent" );

            // the page itself, refused: neither its name in the title nor in the path (S15-2)
            MockHttpServletRequest pageRequest = new MockHttpServletRequest( );
            LocalVariables.setLocal( null, pageRequest, new MockHttpServletResponse( ) );
            pageRequest.addParameter( fr.paris.lutece.portal.web.constants.Parameters.PAGE_ID, String.valueOf( restricted.getId( ) ) );
            assertFalse( _pageService.getPage( pageRequest, 0 ).contains( restricted.getName( ) ), "name of the restricted page not given" );

            // the path of an XPage opened from the restricted page (S16-1)
            MockHttpServletRequest xpageRequest = new MockHttpServletRequest( );
            LocalVariables.setLocal( null, xpageRequest, new MockHttpServletResponse( ) );
            xpageRequest.addParameter( fr.paris.lutece.portal.web.constants.Parameters.PAGE_ID, String.valueOf( restricted.getId( ) ) );
            assertFalse( PortalService.getXPagePathContent( "junitxpage", 0, xpageRequest ).contains( restricted.getName( ) ),
                    "name of the restricted page not in the XPage path" );
            MockHttpServletRequest openRequest = new MockHttpServletRequest( );
            LocalVariables.setLocal( null, openRequest, new MockHttpServletResponse( ) );
            openRequest.addParameter( fr.paris.lutece.portal.web.constants.Parameters.PAGE_ID, String.valueOf( open.getId( ) ) );
            assertTrue( PortalService.getXPagePathContent( "junitxpage", 0, openRequest ).contains( open.getName( ) ), "public page in the path" );
        }
        finally
        {
            _pageService.removePage( restricted.getId( ) );
            _pageService.removePage( open.getId( ) );
            if ( !bStatus )
            {
                System.getProperties( ).remove( "mylutece.authentication.enable" );
                System.getProperties( ).remove( "mylutece.authentication.class" );
                SecurityService.init( );
            }
        }
    }

    private Page createPage( String strRole )
    {
        Page page = new Page( );
        page.setParentPageId( PortalService.getRootPageId( ) );
        page.setPageTemplateId( PageTemplateHome.getPageTemplatesList( ).get( 0 ).getId( ) );
        page.setName( "thumb" + new SecureRandom( ).nextInt( 100000 ) );
        page.setRole( strRole );
        page.setImageContent( new byte [ ] { 1, 2, 3 } );
        page.setMimeType( "image/png" );
        page.setDateUpdate( new Timestamp( System.currentTimeMillis( ) ) );
        _pageService.createPage( page );
        return page;
    }
}
