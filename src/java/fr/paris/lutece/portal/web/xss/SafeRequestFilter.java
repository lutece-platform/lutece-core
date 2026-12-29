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
package fr.paris.lutece.portal.web.xss;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.http.SecurityUtil;

import java.io.IOException;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Refuses, when it is activated, a request whose parameters hold one of the configured characters, with a message page.
 * The parameters are never rewritten: the values are validated field by field and escaped where they are written
 * (FreeMarker auto-escaping, LUT-33153), so a value encoded on input would be shown encoded. Not activated by default.
 */
public abstract class SafeRequestFilter implements Filter
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String PROPERTY_TITLE_REQUEST_PARAMETERS_CONTAINS_XSS_CHARACTERS = "portal.util.message.titleDefault";
    private static final String PROPERTY_REQUEST_PARAMETERS_CONTAINS_XSS_CHARACTERS = "portal.util.message.requestParametersContainsXssCharacters";
    private static final String PARAM_FILTER_XSS_CHARATERS = "xssCharacters";
    private static final String ACTIVATE_XSS_FILTER = "activateXssFilter";
    private String _strXssCharacters;
    private boolean _bActivateXssFilter;

    /**
     * Initializes the filter.
     *
     * @param activateXssFilter
     *            true to refuse a request whose parameters hold one of the characters
     * @param strXssCharacters
     *            the characters refused
     */
    public void initFilter( boolean activateXssFilter, String strXssCharacters )
    {
        _bActivateXssFilter = activateXssFilter;
        _strXssCharacters = strXssCharacters;
    }

    /**
     * Tells at the start that only one of the two properties of the filter is set, which leaves it without effect
     *
     * @param strActivateProperty
     *            the name of the property that enables the filter
     * @param strActivate
     *            its value, null if it is not set
     * @param strCharactersProperty
     *            the name of the property of the characters
     * @param strCharacters
     *            its value, null if it is not set
     */
    protected static void warnIfIncomplete( String strActivateProperty, String strActivate, String strCharactersProperty, String strCharacters )
    {
        if ( strActivate == null || ( Boolean.parseBoolean( strActivate ) && strCharacters == null ) )
        {
            LOGGER.warn( "The property {} is set without {}: the filter of the request parameters has no effect", strActivate == null ? strCharactersProperty : strActivateProperty,
                    strActivate == null ? strActivateProperty : strCharactersProperty );
        }
    }

    /**
     * init the filter from xml configuration
     *
     * @param config The FilterConfig
     */
    public void initFromFilterConfig( FilterConfig config )
    {
        String strParamValue = config.getInitParameter( PARAM_FILTER_XSS_CHARATERS );
        _strXssCharacters = strParamValue;
        String strParamActivate = config.getInitParameter( ACTIVATE_XSS_FILTER );

        if ( strParamActivate != null )
        {
            _bActivateXssFilter = Boolean.valueOf( strParamActivate );
        }
        LOGGER.debug( "XSS filter activation parameter value : {} ", _bActivateXssFilter );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void destroy( )
    {
        // Do nothing
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void doFilter( ServletRequest request, ServletResponse response, FilterChain chain ) throws IOException, ServletException
    {
        HttpServletRequest httpRequest = (HttpServletRequest) request;

        if ( _bActivateXssFilter && _strXssCharacters != null && !_strXssCharacters.trim( ).equals( "" )
                && !SecurityUtil.containsCleanParameters( httpRequest, _strXssCharacters ) )
        {
            HttpServletResponse httpServletResponse = (HttpServletResponse) response;
            httpServletResponse.sendRedirect( getMessageUrl( httpRequest, PROPERTY_REQUEST_PARAMETERS_CONTAINS_XSS_CHARACTERS, null,
                    PROPERTY_TITLE_REQUEST_PARAMETERS_CONTAINS_XSS_CHARACTERS ) );
        }
        else
        {
            chain.doFilter( request, response );
        }
    }

    /**
     * Forward the error message url depends site or admin implementation
     * 
     * @param request
     *            the request {@link HttpServletRequest}
     * @param strMessageKey
     *            the message key
     * @param messageArgs
     *            the message args
     * @param strTitleKey
     *            the title of the message
     * @return url
     */
    protected abstract String getMessageUrl( HttpServletRequest request, String strMessageKey, Object [ ] messageArgs, String strTitleKey );
}
