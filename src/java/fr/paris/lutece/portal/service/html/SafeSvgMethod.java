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

import java.util.List;

import freemarker.core.HTMLOutputFormat;
import freemarker.core.TemplateHTMLOutputModel;
import freemarker.template.TemplateMethodModelEx;
import freemarker.template.TemplateModelException;
import freemarker.template.TemplateScalarModel;

/**
 * FreeMarker method safeSvg( svg ): writes an inline SVG image from data (a site property) sanitized by {@link SvgSanitizer}.
 */
public class SafeSvgMethod implements TemplateMethodModelEx
{
    /**
     * Sanitizes the SVG given as single argument.
     *
     * @param arguments
     *            the SVG markup, a string (null or missing writes nothing)
     * @return the sanitized SVG as HTML markup
     * @throws TemplateModelException
     *             if the argument is not a string
     */
    @Override
    public Object exec( @SuppressWarnings( "rawtypes" ) List arguments ) throws TemplateModelException
    {
        if ( arguments.size( ) != 1 )
        {
            throw new TemplateModelException( "safeSvg( svg ) takes one argument" );
        }

        Object argument = arguments.get( 0 );
        String strSvg;

        if ( argument == null )
        {
            strSvg = null;
        }
        else if ( argument instanceof TemplateHTMLOutputModel )
        {
            strSvg = HTMLOutputFormat.INSTANCE.getMarkupString( (TemplateHTMLOutputModel) argument );
        }
        else if ( argument instanceof TemplateScalarModel )
        {
            strSvg = ( (TemplateScalarModel) argument ).getAsString( );
        }
        else
        {
            throw new TemplateModelException( "safeSvg( svg ) expects a string" );
        }

        return HTMLOutputFormat.INSTANCE.fromMarkup( SvgSanitizer.sanitize( strSvg ) );
    }
}
