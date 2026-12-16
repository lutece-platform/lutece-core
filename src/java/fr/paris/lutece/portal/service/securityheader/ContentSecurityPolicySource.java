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

import java.io.Serializable;

/**
 * A Content-Security-Policy source declared by a plugin for a directive.
 */
public final class ContentSecurityPolicySource implements Serializable
{
    private static final long serialVersionUID = 3349471795616622128L;

    private final String _strPluginName;
    private final String _strDirective;
    private final String _strSource;

    /**
     * Constructor
     *
     * @param strPluginName
     *            the name of the plugin that declares the source
     * @param strDirective
     *            the directive, in lower case
     * @param strSource
     *            the source
     */
    public ContentSecurityPolicySource( String strPluginName, String strDirective, String strSource )
    {
        _strPluginName = strPluginName;
        _strDirective = strDirective;
        _strSource = strSource;
    }

    /**
     * @return the name of the plugin that declares the source
     */
    public String getPluginName( )
    {
        return _strPluginName;
    }

    /**
     * @return the directive, in lower case
     */
    public String getDirective( )
    {
        return _strDirective;
    }

    /**
     * @return the source
     */
    public String getSource( )
    {
        return _strSource;
    }

    @Override
    public String toString( )
    {
        return _strPluginName + ": " + _strDirective + " " + _strSource;
    }
}
