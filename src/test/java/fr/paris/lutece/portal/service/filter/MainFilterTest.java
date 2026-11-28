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
package fr.paris.lutece.portal.service.filter;

import org.junit.jupiter.api.Test;

import java.util.HashMap;

import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;

/**
 * MainFilter Test
 */
public class MainFilterTest extends LuteceTestCase
{
    /**
     * Test of matchFilterUrl method, of class MainFilter.
     */
	@Test
    public void testMatchFilterUrl( )
    {
        System.out.println( "matchFilterUrl" );

        MainFilter instance = new MainFilter( );

        assertTrue( instance.matchFilterUrl( "/*", "/images/test.png" ) );
        assertTrue( instance.matchFilterUrl( "/jsp/*", "/jsp/site/Portal.jsp" ) );
        assertTrue( instance.matchFilterUrl( "/jsp/*", "/jsp" ) );
        assertFalse( instance.matchFilterUrl( "/jsp/*", "/jspaz/" ) );
        assertFalse( instance.matchFilterUrl( "/jsp/*", "/images/test.png" ) );
        assertTrue( instance.matchFilterUrl( "*.jsp", "/jsp/site/Portal.jsp" ) );
        assertFalse( instance.matchFilterUrl( "/jsp/site/*.jsp", "/jsp/site/Portal.png" ) );
    }

    private static MockHttpServletRequest request( String strServletPath, String strPathInfo )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( ) {
            @Override
            public String getPathInfo( )
            {
                return strPathInfo;
            }
        };
        request.setServletPath( strServletPath );
        return request;
    }

    /**
     * A filter declared on a path below a servlet mapped on a path (/servlet/plugins/*, /rest/*) matches the requests of that path
     */
    @Test
    public void testMatchMappingWithPathInfo( )
    {
        MainFilter instance = new MainFilter( );
        LuteceFilter filter = new LuteceFilter( "junit", null, "/servlet/plugins/myplugin/*", PluginService.getCore( ), new HashMap<>( ) );

        assertTrue( instance.matchMapping( filter, request( "/servlet/plugins", "/myplugin/upload" ) ) );
        assertFalse( instance.matchMapping( filter, request( "/servlet/plugins", "/other/upload" ) ) );
        assertTrue( instance.matchMapping( new LuteceFilter( "junit", null, "/jsp/site/*", PluginService.getCore( ), new HashMap<>( ) ),
                request( "/jsp/site/Portal.jsp", null ) ) );
    }

    /**
     * A plugin filter that fails stops the request: the next filters and the resource are not run
     */
    @Test
    public void testFailingFilterStopsTheRequest( ) throws Exception
    {
        Filter failing = new Filter( ) {
            @Override
            public void doFilter( ServletRequest request, ServletResponse response, FilterChain chain )
            {
                throw new IllegalStateException( "junit failing filter" );
            }
        };
        LuteceFilter filter = new LuteceFilter( "junitFailing", failing, "/jsp/site/*", PluginService.getCore( ), new HashMap<>( ) );
        FilterService.getInstance( ).getFilters( ).add( 0, filter );
        try
        {
            boolean [ ] reached = {
                    false
            };
            assertThrows( IllegalStateException.class, ( ) -> new MainFilter( ).doFilter( request( "/jsp/site/Portal.jsp", null ),
                    new MockHttpServletResponse( ), ( req, resp ) -> reached [0] = true ) );
            assertFalse( reached [0], "the resource is not reached" );
        }
        finally
        {
            FilterService.getInstance( ).getFilters( ).remove( filter );
        }
    }
}
