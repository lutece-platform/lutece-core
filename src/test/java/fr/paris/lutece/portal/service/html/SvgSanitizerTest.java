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
package fr.paris.lutece.portal.service.html;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * SvgSanitizer test: the drawing of a logo is kept, what runs or loads something is removed
 */
public class SvgSanitizerTest
{
    @Test
    public void testDrawingKept( )
    {
        String strSvg = "<svg class=\"navbar-brand-image\" width=\"60\" height=\"24\" viewBox=\"0 0 613 150.95\" xmlns=\"http://www.w3.org/2000/svg\">"
                + "<g transform=\"translate(1,2)\"><path d=\"m 232.2,13.8 -5.3,13.7 z\" fill=\"#3c67ff\"/><circle cx=\"5\" cy=\"5\" r=\"2\" fill=\"#ff442a\"/></g></svg>";

        String strResult = SvgSanitizer.sanitize( strSvg );

        assertTrue( strResult.contains( "m 232.2,13.8 -5.3,13.7 z" ), strResult );
        assertTrue( strResult.contains( "#3c67ff" ) && strResult.contains( "#ff442a" ), strResult );
        assertTrue( strResult.contains( "viewBox=\"0 0 613 150.95\"" ) && strResult.contains( "translate(1,2)" ), strResult );
        assertTrue( strResult.contains( "#3c67ff\" /><circle" ), "sibling elements kept apart: " + strResult );
        assertTrue( strResult.contains( "navbar-brand-image" ) && strResult.contains( "<circle" ), strResult );
    }

    @Test
    public void testActiveContentRemoved( )
    {
        String strSvg = "<svg onload=\"alert(1)\"><script>alert(2)</script><path d=\"M0 0\" onclick=\"alert(3)\" style=\"x:expression(1)\"/>"
                + "<a href=\"javascript:alert(4)\"><text>t</text></a><foreignObject><iframe src=\"https://x\"></iframe></foreignObject>"
                + "<use href=\"#x\"/><image href=\"https://x/a.png\"/><path fill=\"url(https://x/#a)\" d=\"M1 1\"/></svg>";

        String strResult = SvgSanitizer.sanitize( strSvg );

        for ( String strForbidden : new String [ ] {
                "alert", "onload", "onclick", "<script", "style", "javascript", "<iframe", "foreignobject", "<use", "<image", "url(", "href"
        } )
        {
            assertFalse( strResult.toLowerCase( ).contains( strForbidden ), strForbidden + " in " + strResult );
        }
        assertTrue( strResult.contains( "<path d=\"M0 0\" />" ) && strResult.contains( "<path d=\"M1 1\" />" ), strResult );
    }

    @Test
    public void testNull( )
    {
        assertEquals( "", SvgSanitizer.sanitize( null ) );
    }

    /**
     * A CDATA section is written as escaped text: its markup never reaches the page
     */
    @Test
    public void testCdataWrittenAsText( )
    {
        String strSvg = "<svg viewBox=\"0 0 10 10\"><title><g><![CDATA[><img src=\"data:,\" onerror=\"alert(1)\">]]></g></title>"
                + "<text><![CDATA[<script>alert(2)</script>]]></text></svg>";

        String strResult = SvgSanitizer.sanitize( strSvg );

        assertFalse( strResult.contains( "<img" ), strResult );
        assertFalse( strResult.contains( "<script" ), strResult );
        assertFalse( strResult.contains( "CDATA" ), strResult );
        assertTrue( strResult.contains( "&lt;script&gt;" ), strResult );
    }
}
