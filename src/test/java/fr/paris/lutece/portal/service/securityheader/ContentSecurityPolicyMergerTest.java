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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Validation and merge of the Content-Security-Policy sources of the plugins: pure functions, tested by tables.
 */
public class ContentSecurityPolicyMergerTest
{
    private static final String P = "myplugin";

    private static ContentSecurityPolicySource src( String strDirective, String strSource )
    {
        return new ContentSecurityPolicySource( P, strDirective, strSource );
    }

    /** A merge case: label, stored policy, sources, expected effective policy, warning expected */
    private record MergeCase( String label, String policy, List<ContentSecurityPolicySource> sources, String expected, boolean warning )
    {
    }

    @Test
    public void testMerge( )
    {
        List<MergeCase> cases = List.of(
                new MergeCase( "directive present", "default-src 'self'; img-src 'self'", List.of( src( "img-src", "https://t.org" ) ),
                        "default-src 'self'; img-src 'self' https://t.org", false ),
                new MergeCase( "directive absent, default-src fallback", "default-src 'self' data:", List.of( src( "img-src", "https://t.org" ) ),
                        "default-src 'self' data:; img-src 'self' data: https://t.org", false ),
                new MergeCase( "directive absent, no fallback", "object-src 'none'; frame-ancestors 'self'", List.of( src( "img-src", "https://t.org" ) ),
                        "object-src 'none'; frame-ancestors 'self'", false ),
                new MergeCase( "directive 'none'", "default-src 'self'; img-src 'none'", List.of( src( "img-src", "https://t.org" ) ),
                        "default-src 'self'; img-src 'none'", true ),
                new MergeCase( "fallback 'none'", "default-src 'none'", List.of( src( "img-src", "https://t.org" ) ), "default-src 'none'", true ),
                new MergeCase( "duplicate, other case", "img-src 'self' https://T.org", List.of( src( "img-src", "https://t.org" ) ),
                        "img-src 'self' https://T.org", false ),
                new MergeCase( "already allowed by the fallback", "default-src 'self' https://t.org", List.of( src( "img-src", "https://t.org" ) ),
                        "default-src 'self' https://t.org", false ),
                new MergeCase( "frame-src falls back to child-src", "default-src 'self'; child-src https://c.org",
                        List.of( src( "frame-src", "https://f.org" ) ), "default-src 'self'; child-src https://c.org; frame-src https://c.org https://f.org",
                        false ),
                new MergeCase( "frame-src falls back to default-src", "default-src 'self'", List.of( src( "frame-src", "https://f.org" ) ),
                        "default-src 'self'; frame-src 'self' https://f.org", false ),
                new MergeCase( "worker-src falls back to child-src", "default-src 'self'; script-src 'self' https://s.org; child-src https://c.org",
                        List.of( src( "worker-src", "https://w.org" ) ),
                        "default-src 'self'; script-src 'self' https://s.org; child-src https://c.org; worker-src https://c.org https://w.org", false ),
                new MergeCase( "worker-src falls back to script-src", "default-src 'none'; script-src 'self'", List.of( src( "worker-src", "https://w.org" ) ),
                        "default-src 'none'; script-src 'self'; worker-src 'self' https://w.org", false ),
                new MergeCase( "worker-src falls back to default-src", "default-src 'self'", List.of( src( "worker-src", "https://w.org" ) ),
                        "default-src 'self'; worker-src 'self' https://w.org", false ),
                new MergeCase( "upper case directives", "DEFAULT-SRC 'self'; IMG-SRC 'SELF'", List.of( src( "img-src", "https://t.org" ) ),
                        "DEFAULT-SRC 'self'; IMG-SRC 'SELF' https://t.org", false ),
                new MergeCase( "final semicolon", "default-src 'self'; img-src 'self';", List.of( src( "img-src", "https://t.org" ) ),
                        "default-src 'self'; img-src 'self' https://t.org", false ),
                new MergeCase( "multiple spaces", "  default-src   'self' ;  img-src\t'self'  ", List.of( src( "img-src", "https://t.org" ) ),
                        "default-src 'self'; img-src 'self' https://t.org", false ),
                new MergeCase( "several policies", "default-src 'self', img-src 'self'", List.of( src( "img-src", "https://t.org" ) ),
                        "default-src 'self', img-src 'self'", true ),
                new MergeCase( "two sources, created once", "default-src 'self'", List.of( src( "img-src", "https://a.org" ), src( "img-src", "https://b.org" ) ),
                        "default-src 'self'; img-src 'self' https://a.org https://b.org", false ),
                new MergeCase( "repeated directive: the first one counts", "img-src 'self'; img-src 'none'", List.of( src( "img-src", "https://t.org" ) ),
                        "img-src 'self' https://t.org; img-src 'none'", false ),
                new MergeCase( "nothing changed keeps the value as written", "default-src 'self' ;", List.of( src( "img-src", "'self'" ) ),
                        "default-src 'self' ;", false ),
                new MergeCase( "no source", "default-src 'self'", List.of( ), "default-src 'self'", false ),
                new MergeCase( "blank policy", "  ", List.of( src( "img-src", "https://t.org" ) ), "  ", false ) );

        for ( MergeCase c : cases )
        {
            ContentSecurityPolicyMerger.MergeResult result = ContentSecurityPolicyMerger.merge( c.policy( ), c.sources( ) );
            assertEquals( c.expected( ), result.getPolicy( ), c.label( ) );
            assertEquals( c.warning( ), !result.getWarnings( ).isEmpty( ), c.label( ) + " (warning)" );
        }
        assertEquals( null, ContentSecurityPolicyMerger.merge( null, List.of( src( "img-src", "https://t.org" ) ) ).getPolicy( ) );
    }

    @Test
    public void testValidate( )
    {
        String [ ] [ ] accepted = {
                { "img-src", "https://tile.openstreetmap.org" }, { "img-src", "https://*.tile.openstreetmap.org" }, { "IMG-SRC ", "tile.org" },
                { "connect-src", "wss://ws.example.org:443" }, { "connect-src", "https://nominatim.openstreetmap.org/search" },
                { "img-src", "data:" }, { "media-src", "blob:" }, { "font-src", "DATA:" }, { "frame-src", "https://player.example.org" },
                { "worker-src", "https://w.example.org:*" }, { "style-src", "https://fonts.googleapis.com" }, { "script-src", "https://cdn.example.org/lib.js" }
        };
        for ( String [ ] c : accepted )
        {
            assertNull( ContentSecurityPolicyMerger.validate( c [0], c [1] ), c [0] + " " + c [1] );
        }

        String [ ] [ ] refused = {
                { "default-src", "https://t.org" }, { "object-src", "https://t.org" }, { "frame-ancestors", "https://t.org" }, { "child-src", "https://t.org" },
                { "", "https://t.org" }, { null, "https://t.org" }, { "img-src", "*" }, { "img-src", "https:" }, { "connect-src", "wss:" },
                { "script-src", "'unsafe-inline'" }, { "script-src", "'UNSAFE-EVAL'" }, { "script-src", "'self'" }, { "script-src", "'nonce-abc'" },
                { "script-src", "data:" }, { "connect-src", "blob:" }, { "img-src", "https://a.org;script-src" }, { "img-src", "https://a.org,b.org" },
                { "img-src", "https://a.org https://b.org" }, { "img-src", " https://a.org" }, { "img-src", "https://*" }, { "img-src", "" },
                { "img-src", null }, { "img-src", "https://a.org/x'y" }
        };
        for ( String [ ] c : refused )
        {
            assertNotNull( ContentSecurityPolicyMerger.validate( c [0], c [1] ), c [0] + " " + c [1] );
        }
        assertEquals( Set.of( "img-src", "connect-src", "media-src", "font-src", "style-src", "script-src", "frame-src", "worker-src" ),
                ContentSecurityPolicyMerger.getAllowedDirectives( ) );
    }

    @Test
    public void testFilterActive( )
    {
        List<ContentSecurityPolicySource> sources = List.of( new ContentSecurityPolicySource( "enabled", "img-src", "https://a.org" ),
                new ContentSecurityPolicySource( "disabled", "img-src", "https://b.org" ),
                new ContentSecurityPolicySource( "refused", "img-src", "https://c.org" ) );

        List<ContentSecurityPolicySource> active = ContentSecurityPolicyMerger.filterActive( sources, name -> !"disabled".equals( name ),
                "refused"::equals );

        assertEquals( 1, active.size( ) );
        assertEquals( "https://a.org", active.get( 0 ).getSource( ) );
    }

    @Test
    public void testIsContentSecurityPolicy( )
    {
        assertTrue( ContentSecurityPolicyMerger.isContentSecurityPolicy( "Content-Security-Policy" ) );
        assertTrue( ContentSecurityPolicyMerger.isContentSecurityPolicy( "content-security-policy-report-only" ) );
        assertFalse( ContentSecurityPolicyMerger.isContentSecurityPolicy( "X-Frame-Options" ) );
        assertFalse( ContentSecurityPolicyMerger.isContentSecurityPolicy( null ) );
    }

    @Test
    public void testCollect( )
    {
        Map<String, List<String>> mapSources = new LinkedHashMap<>( );
        mapSources.put( "IMG-SRC", List.of( "https://tile.org", "*", "https://tile.org" ) );
        mapSources.put( "script-src", List.of( "'unsafe-inline'" ) );
        mapSources.put( "default-src", List.of( "https://x.org" ) );
        mapSources.put( "media-src", null );
        List<IContentSecurityPolicySourceProvider> providers = new ArrayList<>( );
        providers.add( provider( P, mapSources ) );
        providers.add( provider( " ", Map.of( "img-src", List.of( "https://noname.org" ) ) ) );
        providers.add( provider( "nosources", null ) );
        providers.add( new IContentSecurityPolicySourceProvider( ) {
            @Override
            public String getPluginName( )
            {
                return "failing";
            }

            @Override
            public Map<String, List<String>> getSources( )
            {
                throw new IllegalStateException( "test" );
            }
        } );
        providers.add( provider( "other", Map.of( "connect-src", List.of( "https://api.org" ) ) ) );

        List<ContentSecurityPolicySource> sources = ContentSecurityPolicySourceService.collect( providers );

        assertEquals( 2, sources.size( ), sources.toString( ) );
        assertEquals( P, sources.get( 0 ).getPluginName( ) );
        assertEquals( "img-src", sources.get( 0 ).getDirective( ) );
        assertEquals( "https://tile.org", sources.get( 0 ).getSource( ) );
        assertEquals( "other", sources.get( 1 ).getPluginName( ) );
    }

    private static IContentSecurityPolicySourceProvider provider( String strPluginName, Map<String, List<String>> mapSources )
    {
        return new IContentSecurityPolicySourceProvider( ) {
            @Override
            public String getPluginName( )
            {
                return strPluginName;
            }

            @Override
            public Map<String, List<String>> getSources( )
            {
                return mapSources;
            }
        };
    }
}
