/*
 * Copyright (c) 2026, Oveduumnakal
 * All rights reserved.
 */
package com.oveduumnakal.gielinorgo;

/** Hands a party message to a player who says yes to every challenge, for tests of what follows the yes. */
final class FriendAnswers
{
	private FriendAnswers()
	{
	}

	/**
	 * Receives a message and, when it left a challenge of its sender open, accepts that challenge at once.
	 *
	 * @param friends the receiving player
	 * @param message the message
	 * @param myId the receiving player's party member id
	 * @param senderName the sender's name
	 * @param data the receiving player's save
	 * @param steering whether the receiving player has Choose battle actions on
	 * @return the battle the message or the yes led to, or null
	 */
	static TeamBattleResult takeUp(FriendBattles friends, GielinorGoPartyMessage message, long myId,
		String senderName, SaveData data, boolean steering)
	{
		TeamBattleResult result = friends.receive(message, myId, senderName, data, true);
		long battle = friends.challengeFrom(message.getMemberId());
		if (!GielinorGoPartyMessage.CHALLENGE.equals(message.kind()) || battle == 0)
			return result;

		return friends.answer(message.getMemberId(), battle, data, true, steering, true);
	}
}
