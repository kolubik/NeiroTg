package com.radolyn.ayugram.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AyuPrivacyRulesTest {

    private static final AyuPrivacyRules.UserResolver KNOWN = id -> {
        TLRPC.TL_inputUser user = new TLRPC.TL_inputUser();
        user.user_id = id;
        return user;
    };
    private static final AyuPrivacyRules.UserResolver UNKNOWN = id -> null;

    private static TLRPC.TL_privacyValueAllowUsers allowUsers(Long... ids) {
        TLRPC.TL_privacyValueAllowUsers rule = new TLRPC.TL_privacyValueAllowUsers();
        rule.users.addAll(Arrays.asList(ids));
        return rule;
    }

    private static List<TLRPC.PrivacyRule> rules(TLRPC.PrivacyRule... rules) {
        return new ArrayList<>(Arrays.asList(rules));
    }

    @Test
    public void everyKnownRuleIsRebuiltOneForOne() {
        TLRPC.TL_privacyValueDisallowChatParticipants chats = new TLRPC.TL_privacyValueDisallowChatParticipants();
        chats.chats.add(77L);
        List<TLRPC.PrivacyRule> current = rules(new TLRPC.TL_privacyValueAllowContacts(), allowUsers(5L, 6L),
                chats, new TLRPC.TL_privacyValueDisallowAll());

        ArrayList<TLRPC.InputPrivacyRule> input = AyuPrivacyRules.toInput(current, KNOWN);
        assertNotNull(input);
        assertEquals(4, input.size());
        assertTrue(input.get(0) instanceof TLRPC.TL_inputPrivacyValueAllowContacts);
        assertEquals(2, ((TLRPC.TL_inputPrivacyValueAllowUsers) input.get(1)).users.size());
        assertEquals(Long.valueOf(77L), ((TLRPC.TL_inputPrivacyValueDisallowChatParticipants) input.get(2)).chats.get(0));
        assertTrue(input.get(3) instanceof TLRPC.TL_inputPrivacyValueDisallowAll);
    }

    @Test
    public void anUnknownUserStopsEverything() {
        assertNull(AyuPrivacyRules.toInput(rules(allowUsers(5L)), UNKNOWN));
        assertEquals("TL_privacyValueAllowUsers", AyuPrivacyRules.firstUnsupported(rules(allowUsers(5L)), UNKNOWN));
        assertNull(AyuPrivacyRules.firstUnsupported(rules(allowUsers(5L)), KNOWN));
    }

    @Test
    public void sameIgnoresOrderButNotContent() {
        assertTrue(AyuPrivacyRules.same(
                rules(new TLRPC.TL_privacyValueAllowContacts(), allowUsers(6L, 5L)),
                rules(allowUsers(5L, 6L), new TLRPC.TL_privacyValueAllowContacts())));
        assertFalse(AyuPrivacyRules.same(
                rules(allowUsers(5L)), rules(allowUsers(6L))));
        assertFalse(AyuPrivacyRules.same(
                rules(new TLRPC.TL_privacyValueAllowContacts()), rules(new TLRPC.TL_privacyValueAllowAll())));
    }

    @Test
    public void everyoneOnlyWhenAllAllowAll() {
        assertTrue(AyuPrivacyRules.allowsEveryone(rules(new TLRPC.TL_privacyValueAllowAll())));
        assertFalse(AyuPrivacyRules.allowsEveryone(rules()));
        assertFalse(AyuPrivacyRules.allowsEveryone(rules(new TLRPC.TL_privacyValueAllowAll(), allowUsers(1L))));
    }
}
