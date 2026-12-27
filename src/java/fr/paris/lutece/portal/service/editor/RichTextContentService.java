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

package fr.paris.lutece.portal.service.editor;

import java.util.List;
import java.util.stream.Collectors;

import org.apache.commons.text.StringEscapeUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.parser.Parser;
import org.jsoup.safety.Safelist;

import fr.paris.lutece.portal.service.html.XSSSanitizerException;
import fr.paris.lutece.portal.service.html.XSSSanitizerService;
import fr.paris.lutece.portal.service.template.HtmlMarkup;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import freemarker.core.TemplateHTMLOutputModel;
import jakarta.enterprise.inject.spi.CDI;

/**
 * Renders stored rich text content (HTML, or Markdown / BBCode for a parser declaring their prefix) to HTML that can be
 * displayed. It is the single exit point of rich content: whatever its format, the HTML it returns is always
 * sanitized, so a parser only converts and plain HTML no longer bypasses the cleaning (LUT-33153).
 */
public class RichTextContentService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    /** A character no content holds (private use area), marking the line breaks while the tags are removed */
    private static final String LINE_BREAK = "\uE000";
    private static List<IRichTextContentParser> _parsers = CDI.current( ).select( IRichTextContentParser.class ).stream( ).collect( Collectors.toList( ) );

    /**
     * Private constructor: static methods only.
     */
    private RichTextContentService( )
    {
    }

    /**
     * Converts a stored rich content to HTML, then sanitizes it. A content no parser claims is HTML.
     *
     * @param content
     *            the stored content, may be null
     * @return the sanitized HTML, empty for null
     * @throws RichTextParsingException
     *             if the parser of the content fails
     */
    public static String getContent( String content ) throws RichTextParsingException
    {
        if ( content == null )
        {
            return "";
        }

        return sanitize( convert( content ) );
    }

    /**
     * Converts a stored rich content to HTML, without sanitizing it: for a FreeMarker template source written by an administrator (a mail template
     * stored in the database), which is rendered afterwards. The sanitizer would break the template: it encodes the markers of a link
     * (<code>href="${url}"</code> becomes <code>href="$%7burl%7d"</code>).
     *
     * @param content
     *            the stored content, may be null
     * @return the HTML, empty for null
     * @throws RichTextParsingException
     *             if the parser of the content fails
     */
    public static String getTemplateSource( String content ) throws RichTextParsingException
    {
        if ( content == null )
        {
            return "";
        }

        return convert( content );
    }

    /**
     * Renders a stored rich content for a template: the sanitized HTML as a FreeMarker markup value, written as is by
     * <code>${content}</code>. If the content cannot be converted or sanitized, it is returned escaped: never as raw
     * HTML.
     *
     * @param content
     *            the stored content, may be null
     * @return the markup value, never null
     */
    public static TemplateHTMLOutputModel getMarkup( String content )
    {
        try
        {
            return HtmlMarkup.of( getContent( content ) );
        }
        catch( RichTextParsingException | RuntimeException e )
        {
            LOGGER.error( "Rich text content rendered as text: it could not be converted or sanitized", e );
            return HtmlMarkup.of( StringEscapeUtils.escapeHtml4( content ) );
        }
    }

    /**
     * Renders a stored rich content as plain text, for the consumers that do not read HTML: a text message, a subject, a
     * plain text e-mail, a notification status. The content is converted and sanitized as for a page, then its tags are
     * removed (a paragraph, a list item or a line break gives a new line) and its entities decoded. The result is text:
     * a consumer writing it into HTML escapes it.
     *
     * @param content
     *            the stored content, may be null
     * @return the plain text, empty for null
     * @throws RichTextParsingException
     *             if the parser of the content fails
     */
    public static String getText( String content ) throws RichTextParsingException
    {
        Document document = Jsoup.parseBodyFragment( getContent( content ) );
        document.outputSettings( ).prettyPrint( false );
        document.select( "br" ).after( LINE_BREAK );
        document.select( "p, div, li, tr, h1, h2, h3, h4, h5, h6" ).before( LINE_BREAK );
        String strText = Jsoup.clean( document.body( ).html( ), "", Safelist.none( ), new Document.OutputSettings( ).prettyPrint( false ) );
        return Parser.unescapeEntities( strText.replace( LINE_BREAK, "\n" ), false ).replaceAll( "\n{3,}", "\n\n" ).strip( );
    }

    /**
     * Converts a content with the parser declaring its prefix, if any.
     *
     * @param content
     *            the stored content
     * @return the HTML
     * @throws RichTextParsingException
     *             if the parser fails
     */
    private static String convert( String content ) throws RichTextParsingException
    {
        for ( IRichTextContentParser parser : _parsers )
        {
            String strPrefix = parser.getPrefix( );
            if ( strPrefix != null && !strPrefix.isEmpty( ) && content.startsWith( strPrefix ) )
            {
                return parser.parseContent( content.substring( strPrefix.length( ) ) );
            }
        }

        return content;
    }

    /**
     * Sanitizes HTML.
     *
     * @param strHtml
     *            the HTML
     * @return the sanitized HTML
     * @throws RichTextParsingException
     *             if the sanitizer fails
     */
    private static String sanitize( String strHtml ) throws RichTextParsingException
    {
        try
        {
            return XSSSanitizerService.sanitize( strHtml );
        }
        catch( XSSSanitizerException e )
        {
            throw new RichTextParsingException( "Unable to sanitize rich text content", e );
        }
    }
}
