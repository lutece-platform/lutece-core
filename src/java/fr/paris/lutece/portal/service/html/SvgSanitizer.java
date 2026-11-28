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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.CDataNode;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Entities;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Parser;

/**
 * Sanitizes an SVG image written inline in a page (the SVG logo of the site properties). The SVG is read as XML: the drawing elements
 * and their presentation attributes are kept; scripts, event attributes, links, styles, ids, foreign content and any value loading a
 * resource are removed.
 */
public final class SvgSanitizer
{
    private static final Set<String> ELEMENTS = Set.of( "svg", "g", "path", "rect", "circle", "ellipse", "line", "polyline", "polygon", "text",
            "tspan", "title", "desc" );
    private static final Set<String> ATTRIBUTES = Set.of( "viewbox", "width", "height", "x", "y", "x1", "y1", "x2", "y2", "cx", "cy", "r", "rx",
            "ry", "d", "points", "fill", "fill-rule", "fill-opacity", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin",
            "stroke-miterlimit", "stroke-opacity", "stroke-dasharray", "opacity", "transform", "clip-rule", "preserveaspectratio", "font-size",
            "font-family", "font-weight", "text-anchor", "dominant-baseline", "class", "role", "aria-hidden", "aria-label", "focusable",
            "xmlns" );
    // a value that loads or runs something, or leaves the attribute
    private static final Pattern FORBIDDEN_VALUE = Pattern.compile( "(?i).*([<>\"`\\\\]|url\\s*\\(|expression|script:|data:).*", Pattern.DOTALL );

    private SvgSanitizer( )
    {
    }

    /**
     * Sanitizes an inline SVG image.
     *
     * @param strSvg
     *            the SVG markup, may be null
     * @return the sanitized markup: the svg elements of the source, cleaned; empty for null or a source without svg element
     */
    public static String sanitize( String strSvg )
    {
        if ( strSvg == null )
        {
            return "";
        }

        Document document = Jsoup.parse( strSvg, "", Parser.xmlParser( ) );
        document.outputSettings( ).syntax( Document.OutputSettings.Syntax.xml ).prettyPrint( false ).escapeMode( Entities.EscapeMode.xhtml );

        StringBuilder sbResult = new StringBuilder( );

        for ( Element root : document.children( ) )
        {
            if ( "svg".equals( root.tagName( ).toLowerCase( Locale.ROOT ) ) )
            {
                clean( root );
                sbResult.append( root.outerHtml( ) );
            }
        }

        return sbResult.toString( );
    }

    /**
     * Removes from an element the attributes and the children that are not allowed
     *
     * @param element
     *            an allowed element
     */
    private static void clean( Element element )
    {
        List<String> listRemovedAttributes = new ArrayList<>( );

        for ( Attribute attribute : element.attributes( ) )
        {
            if ( !ATTRIBUTES.contains( attribute.getKey( ).toLowerCase( Locale.ROOT ) ) || FORBIDDEN_VALUE.matcher( attribute.getValue( ) ).matches( ) )
            {
                listRemovedAttributes.add( attribute.getKey( ) );
            }
        }

        listRemovedAttributes.forEach( element::removeAttr );

        for ( Node child : new ArrayList<>( element.childNodes( ) ) )
        {
            if ( child instanceof Element && ELEMENTS.contains( ( (Element) child ).tagName( ).toLowerCase( Locale.ROOT ) ) )
            {
                clean( (Element) child );
            }
            else if ( child instanceof CDataNode )
            {
                // a CDATA section is a TextNode written raw: its content becomes plain text, escaped when written
                child.replaceWith( new TextNode( ( (CDataNode) child ).text( ) ) );
            }
            else if ( !( child instanceof TextNode ) )
            {
                child.remove( );
            }
        }
    }
}
