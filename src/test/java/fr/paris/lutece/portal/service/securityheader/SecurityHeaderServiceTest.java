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
package fr.paris.lutece.portal.service.securityheader;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.securityheader.SecurityHeader;
import fr.paris.lutece.portal.business.securityheader.SecurityHeaderConfigHome;
import fr.paris.lutece.portal.business.securityheader.SecurityHeaderConfigItem;
import fr.paris.lutece.portal.business.securityheader.SecurityHeaderHome;
import fr.paris.lutece.portal.business.securityheader.SecurityHeaderPageCategory;
import fr.paris.lutece.portal.business.securityheader.SecurityHeaderType;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.securityheader.SecurityHeaderUtil;
import jakarta.inject.Inject;

/**
 * Tests the active security headers served to the filters on every request.
 */
public class SecurityHeaderServiceTest extends LuteceTestCase
{
    private static final String TYPE = SecurityHeaderType.PAGE.getCode( );
    private static final String CATEGORY = SecurityHeaderPageCategory.ALL.getCode( );

    @Inject
    private SecurityHeaderService _service;
    private SecurityHeader _header;

    /**
     * Creates an active header.
     */
    @BeforeEach
    protected void createHeader( )
    {
        _header = new SecurityHeader( );
        _header.setName( "X-Test-" + UUID.randomUUID( ) );
        _header.setValue( "test" );
        _header.setDescription( "test" );
        _header.setType( TYPE );
        _header.setPageCategory( CATEGORY );
        _service.create( _header );
        _service.enable( _header.getId( ) );
    }

    /**
     * Removes the header.
     */
    @AfterEach
    protected void removeHeader( )
    {
        SecurityHeaderHome.remove( _header.getId( ) );
        _service.getSecurityHeaderCache( ).resetCache( );
    }

    private boolean isActive( )
    {
        Collection<SecurityHeader> headers = _service.findActive( TYPE, CATEGORY );
        return headers != null && headers.stream( ).anyMatch( header -> header.getName( ).equals( _header.getName( ) ) );
    }

    /**
     * A change made on this instance resets the cache: the headers are read again.
     */
    @Test
    public void testChangeOnThisInstance( )
    {
        assertTrue( isActive( ) );
        _service.disable( _header.getId( ) );
        assertFalse( isActive( ) );
    }

    /**
     * Another instance reloaded the headers after a change (the cache is shared): this instance rebuilds its active headers.
     */
    @Test
    public void testReloadByAnotherInstance( )
    {
        Assumptions.assumeTrue( _service.getSecurityHeaderCache( ).isCacheEnable( ), "the security header cache is disabled" );
        assertTrue( isActive( ) );

        SecurityHeaderHome.updateIsActive( _header.getId( ), false );
        SecurityHeader loaded = new SecurityHeader( );
        loaded.setId( -1 );
        loaded.setName( SecurityHeaderService.KEY_LOADED );
        loaded.setValue( UUID.randomUUID( ).toString( ) );
        _service.getSecurityHeaderCache( ).put( SecurityHeaderService.KEY_LOADED, loaded );

        assertFalse( isActive( ) );
    }

    /**
     * The load marker is not a security header.
     */
    @Test
    public void testLoadMarkerNotListed( )
    {
        assertTrue( isActive( ) );
        assertTrue( _service.findAllSorted( Locale.FRENCH ).stream( ).noneMatch( header -> SecurityHeaderService.KEY_LOADED.equals( header.getName( ) ) ) );
        assertTrue( _service.findAllSorted( Locale.FRENCH ).stream( ).anyMatch( header -> header.getName( ).equals( _header.getName( ) ) ) );
    }

    /**
     * The active headers carry their URL config items, with or without the cache.
     */
    @Test
    public void testActiveHeaderHasItsConfigItems( )
    {
        SecurityHeaderConfigItem item = new SecurityHeaderConfigItem( );
        item.setIdSecurityHeader( _header.getId( ) );
        item.setUrlPattern( "/jsp/site/Portal.jsp?page=test*" );
        item.setHeaderCustomValue( "custom" );
        SecurityHeaderConfigHome.create( item );
        boolean bCacheEnabled = _service.getSecurityHeaderCache( ).isCacheEnable( );

        try
        {
            for ( boolean bEnable : new boolean [ ] {
                    true, false
            } )
            {
                _service.getSecurityHeaderCache( ).enableCache( bEnable );
                _service.getSecurityHeaderCache( ).resetCache( );

                SecurityHeader active = _service.findActive( TYPE, CATEGORY ).stream( )
                        .filter( header -> header.getName( ).equals( _header.getName( ) ) ).findFirst( ).orElse( null );
                assertNotNull( active );
                assertNotNull( active.getSecurityHeaderConfigItemList( ) );
                assertEquals( 1, active.getSecurityHeaderConfigItemList( ).size( ), "cache enabled: " + bEnable );
                assertEquals( "custom", active.getSecurityHeaderConfigItemList( ).get( 0 ).getHeaderCustomValue( ) );
            }
        }
        finally
        {
            _service.getSecurityHeaderCache( ).enableCache( bCacheEnabled );
            SecurityHeaderConfigHome.remove( item.getIdConfigItem( ) );
        }
    }

    /**
     * Removing a header removes its URL config items.
     */
    @Test
    public void testRemoveHeaderRemovesItsConfigItems( )
    {
        SecurityHeaderConfigItem item = new SecurityHeaderConfigItem( );
        item.setIdSecurityHeader( _header.getId( ) );
        item.setUrlPattern( "/jsp/site/Portal.jsp?page=test*" );
        item.setHeaderCustomValue( "custom" );
        SecurityHeaderConfigHome.create( item );

        _service.remove( _header.getId( ) );

        assertTrue( SecurityHeaderConfigHome.findBySecurityHeaderId( _header.getId( ) ).isEmpty( ) );
        assertNull( SecurityHeaderConfigHome.findByPrimaryKey( item.getIdConfigItem( ) ) );
    }

    private static MockHttpServletRequest request( String strQuery )
    {
        return new MockHttpServletRequest( ) {
            @Override
            public String getServletPath( )
            {
                return "/jsp/site/Portal.jsp";
            }

            @Override
            public String getQueryString( )
            {
                return strQuery;
            }
        };
    }

    private static SecurityHeader policy( String strName, String strValue, String strCustomValue )
    {
        SecurityHeaderConfigItem item = new SecurityHeaderConfigItem( );
        item.setIdConfigItem( 7 );
        item.setIdSecurityHeader( 3 );
        item.setUrlPattern( "/jsp/site/Portal.jsp?page=map*" );
        item.setHeaderCustomValue( strCustomValue );
        SecurityHeader header = new SecurityHeader( );
        header.setId( 3 );
        header.setName( strName );
        header.setValue( strValue );
        header.setType( TYPE );
        header.setPageCategory( CATEGORY );
        header.setActive( true );
        header.setSecurityHeaderConfigItemList( List.of( item ) );
        return header;
    }

    /**
     * The sources of the plugins are merged into the value and into each value by URL pattern of a Content-Security-Policy
     * (enforced or report only); the header given, which the cache may hold, keeps the values stored by the administrator.
     */
    @Test
    public void testEffectiveContentSecurityPolicy( )
    {
        List<ContentSecurityPolicySource> sources = List.of( new ContentSecurityPolicySource( "myplugin", "img-src", "https://tile.org" ) );
        for ( String strName : new String [ ] { ContentSecurityPolicyMerger.HEADER_CSP, ContentSecurityPolicyMerger.HEADER_CSP_REPORT_ONLY } )
        {
            SecurityHeader stored = policy( strName, "default-src 'self'; img-src 'self'", "default-src 'self'" );

            SecurityHeader effective = _service.getEffectiveSecurityHeader( stored, sources );

            assertEquals( "default-src 'self'; img-src 'self' https://tile.org", effective.getEffectiveValue( ), strName );
            assertEquals( "default-src 'self'; img-src 'self'", effective.getValue( ), strName + ": stored value kept on the copy" );
            assertEquals( "default-src 'self'; img-src 'self' https://tile.org",
                    SecurityHeaderUtil.getSecurityHeaderValue( request( "page=search" ), effective ), strName );
            assertEquals( "default-src 'self'; img-src 'self' https://tile.org",
                    SecurityHeaderUtil.getSecurityHeaderValue( request( "page=map" ), effective ), strName + ": value by URL pattern" );
            SecurityHeaderConfigItem effectiveItem = effective.getSecurityHeaderConfigItemList( ).get( 0 );
            assertEquals( "default-src 'self'", effectiveItem.getHeaderCustomValue( ) );
            assertEquals( 7, effectiveItem.getIdConfigItem( ) );
            assertEquals( "/jsp/site/Portal.jsp?page=map*", effectiveItem.getUrlPattern( ) );

            // The stored header is not changed
            assertEquals( "default-src 'self'; img-src 'self'", stored.getValue( ) );
            assertEquals( "default-src 'self'; img-src 'self'", stored.getEffectiveValue( ) );
            assertEquals( "default-src 'self'", stored.getSecurityHeaderConfigItemList( ).get( 0 ).getEffectiveHeaderCustomValue( ) );
            assertEquals( "default-src 'self'", SecurityHeaderUtil.getSecurityHeaderValue( request( "page=map" ), stored ) );
        }
    }

    /**
     * A header that is not a Content-Security-Policy, or no active source, leaves the header as it is.
     */
    @Test
    public void testNoMergeOutsideContentSecurityPolicy( )
    {
        List<ContentSecurityPolicySource> sources = List.of( new ContentSecurityPolicySource( "myplugin", "img-src", "https://tile.org" ) );
        SecurityHeader other = policy( "X-Frame-Options", "img-src 'self'", "img-src 'self'" );
        SecurityHeader csp = policy( ContentSecurityPolicyMerger.HEADER_CSP, "img-src 'self'", "img-src 'self'" );

        assertTrue( other == _service.getEffectiveSecurityHeader( other, sources ) );
        assertTrue( csp == _service.getEffectiveSecurityHeader( csp, List.of( ) ) );
    }

    /**
     * The refusal of the administrator is kept in the datastore; a plugin that declares no source cannot be refused.
     */
    @Test
    public void testRefusalByTheAdministrator( )
    {
        ContentSecurityPolicySourceService sourceService = jakarta.enterprise.inject.spi.CDI.current( ).select( ContentSecurityPolicySourceService.class ).get( );
        String strPlugin = "csptest" + UUID.randomUUID( ).toString( ).substring( 0, 8 );
        try
        {
            assertFalse( sourceService.isRefused( strPlugin ) );
            sourceService.setRefused( strPlugin, true );
            assertTrue( sourceService.isRefused( strPlugin ) );
            sourceService.setRefused( strPlugin, false );
            assertFalse( sourceService.isRefused( strPlugin ) );

            assertFalse( _service.setContentSecurityPolicySourcesRefused( strPlugin, true ), "no source declared by this plugin" );
            assertFalse( sourceService.isRefused( strPlugin ) );
            assertFalse( _service.setContentSecurityPolicySourcesRefused( null, true ) );
        }
        finally
        {
            sourceService.setRefused( strPlugin, false );
        }
    }
}
