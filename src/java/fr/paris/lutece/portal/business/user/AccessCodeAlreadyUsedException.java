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
package fr.paris.lutece.portal.business.user;

import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.util.sql.DAOUtil;

/**
 * Thrown when the database refuses to store an administrator because its access code is already the access code of another administrator (unique
 * constraint uk_core_admin_user_access_code, which compares the access codes without case): two creations with the same access code made at the
 * same time both pass the check of a free access code, the database keeps one of them. It is part of the expected behaviour of the callers, which
 * report the usual « access code already used »: no critical log is written for it.
 */
public class AccessCodeAlreadyUsedException extends AppException
{
    /** The unique constraint on the access code */
    public static final String CONSTRAINT_NAME = "uk_core_admin_user_access_code";

    private static final long serialVersionUID = -2364780117345539416L;
    private static final String MESSAGE = "The access code is already used by another administrator";
    private static final int MAX_CAUSE_DEPTH = 20;

    /**
     * Constructor
     *
     * @param cause
     *            the error of the database, or null when the violation was reported without error
     */
    public AccessCodeAlreadyUsedException( Throwable cause )
    {
        super( MESSAGE, cause, false );
    }

    /**
     * Tells whether an error of the database is the violation of the unique constraint on the access code: an integrity constraint violation whose
     * message, or the message of one of its causes, names the constraint (MariaDB/MySQL, PostgreSQL and HSQLDB all do, whatever its case)
     *
     * @param e
     *            the error
     * @return true for a violation of the unique constraint on the access code
     */
    public static boolean isAccessCodeViolation( Throwable e )
    {
        if ( !DAOUtil.isIntegrityConstraintViolation( e ) )
        {
            return false;
        }

        Throwable cause = e;
        int nDepth = 0;

        while ( ( cause != null ) && ( nDepth++ < MAX_CAUSE_DEPTH ) )
        {
            if ( ( cause.getMessage( ) != null ) && cause.getMessage( ).toLowerCase( java.util.Locale.ROOT ).contains( CONSTRAINT_NAME ) )
            {
                return true;
            }

            cause = cause.getCause( );
        }

        return false;
    }
}
