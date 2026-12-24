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

import fr.paris.lutece.util.sql.DAOUtil;

/**
 * The databases of the sites compare the access codes without case: the collation lutece_ci on PostgreSQL, the default _ci collations on
 * MariaDB/MySQL. The HSQLDB database of the tests compares them with case: the tests that need the behaviour of the sites give the column the type
 * VARCHAR_IGNORECASE (HSQLDB only). The unique constraint on the access code is dropped around the change, and added again when the test keeps it,
 * so that its index follows the new comparison.
 */
public final class AccessCodeCaseEmulation
{
    private static final String SQL_DROP_CONSTRAINT = "ALTER TABLE core_admin_user DROP CONSTRAINT " + AccessCodeAlreadyUsedException.CONSTRAINT_NAME;
    private static final String SQL_ADD_CONSTRAINT = "ALTER TABLE core_admin_user ADD CONSTRAINT " + AccessCodeAlreadyUsedException.CONSTRAINT_NAME
            + " UNIQUE ( access_code )";
    private static final String SQL_ALTER_ACCESS_CODE = "ALTER TABLE core_admin_user ALTER COLUMN access_code ";

    private AccessCodeCaseEmulation( )
    {
    }

    /**
     * Compare the access codes without case, as the databases of the sites do
     *
     * @param bWithConstraint
     *            true to keep the unique constraint (a site where it is added), false to drop it (a site where it is not added yet because two access
     *            codes differ only by case)
     */
    public static void compareWithoutCase( boolean bWithConstraint )
    {
        execute( SQL_DROP_CONSTRAINT );
        execute( SQL_ALTER_ACCESS_CODE + "VARCHAR_IGNORECASE(100)" );

        if ( bWithConstraint )
        {
            execute( SQL_ADD_CONSTRAINT );
        }
    }

    /**
     * Compare the access codes with case again, with the unique constraint, as the database of the tests is created
     *
     * @param bWithConstraint
     *            the value given to {@link #compareWithoutCase(boolean)}
     */
    public static void restore( boolean bWithConstraint )
    {
        if ( bWithConstraint )
        {
            execute( SQL_DROP_CONSTRAINT );
        }

        execute( SQL_ALTER_ACCESS_CODE + "VARCHAR(100)" );
        execute( SQL_ADD_CONSTRAINT );
    }

    private static void execute( String strSql )
    {
        try ( DAOUtil daoUtil = new DAOUtil( strSql ) )
        {
            daoUtil.executeUpdate( );
        }
    }
}
