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
package fr.paris.lutece.portal.service.search;

/**
 * Thrown by a {@link SearchEngine} that cannot give the results of a search: an empty list would tell the visitor that nothing matches. The engine writes the
 * failure in the logs, its callers do not.
 */
public class SearchEngineException extends RuntimeException
{
    private static final long serialVersionUID = 1L;
    private final boolean _bQueryRefused;

    /**
     * Constructor
     *
     * @param strMessage
     *            the message, without the query of the visitor
     * @param cause
     *            the cause
     * @param bQueryRefused
     *            true if the engine refused the query, false if the engine is unavailable
     */
    public SearchEngineException( String strMessage, Throwable cause, boolean bQueryRefused )
    {
        super( strMessage, cause );
        _bQueryRefused = bQueryRefused;
    }

    /**
     * Tells a query that the engine refuses from an engine that is unavailable
     *
     * @return true if the engine refused the query
     */
    public boolean isQueryRefused( )
    {
        return _bQueryRefused;
    }
}
